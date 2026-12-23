package com.inventory.client;

import com.fasterxml.jackson.core.StreamWriteFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;

/** HTTP + JSON with one of the services, on behalf of the current session. Thread-safe. */
final class Transport {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    /** Refreshing every label takes longer than anything else. */
    static final Duration LONG_TIMEOUT = Duration.ofMinutes(3);

    static final ObjectMapper JSON = JsonMapper.builder()
            .addModule(new JavaTimeModule())
                        .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .enable(StreamWriteFeature.WRITE_BIGDECIMAL_AS_PLAIN)
            // A newer server may say more than this client understands.
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .build();

    private final HttpClient http;
    private final String name;
    private final String baseUrl;
    private final Session session;

    Transport(HttpClient http, String name, String baseUrl, Session session) {
        this.http = http;
        this.name = name;
        this.baseUrl = baseUrl;
        this.session = session;
    }

    String name() {
        return name;
    }

    String address() {
        return baseUrl;
    }

    <T> T get(String path, Class<T> type) {
        return read(send(request(path).GET()), type);
    }

    <T> T post(String path, Object body, Class<T> type) {
        return read(send(withBody("POST", path, body)), type);
    }

    <T> T put(String path, Object body, Class<T> type) {
        return read(send(withBody("PUT", path, body)), type);
    }

    void post(String path, Object body) {
        send(withBody("POST", path, body));
    }

    void put(String path, Object body) {
        send(withBody("PUT", path, body));
    }

    void delete(String path) {
        send(request(path).DELETE());
    }

    <T> T delete(String path, Class<T> type) {
        return read(send(request(path).DELETE()), type);
    }

    <T> T postText(String path, String text, Class<T> type) {
        return read(send(request(path)
                .header("Content-Type", "text/plain; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(text, StandardCharsets.UTF_8))), type);
    }

    <T> T postSlowly(String path, Class<T> type) {
        return read(send(request(path).timeout(LONG_TIMEOUT)
                .POST(HttpRequest.BodyPublishers.noBody())), type);
    }

    byte[] getBytes(String path) {
        return send(request(path).GET()).body();
    }

    /** Sends a file as the request body, without a time limit: large files take long. */
    <T> T postFile(String path, Path file, String contentType, Progress progress, Class<T> type)
            throws IOException {
        HttpRequest.Builder request = authorised(path)
                .header("Content-Type", contentType)
                .POST(new CountingPublisher(HttpRequest.BodyPublishers.ofFile(file), progress));
        return read(send(request), type);
    }

    /** Saves a response body to a file. The target is only touched if everything arrived. */
    void download(String path, Path target, Progress progress) throws IOException {
        Path folder = target.toAbsolutePath().getParent();
        Path partial = Files.createTempFile(folder, ".download-", ".part");
        try {
            byte[][] refusal = new byte[1][];
            HttpResponse.BodyHandler<Path> handler = info -> {
                if (info.statusCode() != 200) {
                    return HttpResponse.BodySubscribers.mapping(
                            HttpResponse.BodySubscribers.ofByteArray(), bytes -> {
                                refusal[0] = bytes;
                                return null;
                            });
                }
                long total = info.headers().firstValueAsLong("Content-Length").orElse(-1);
                return new CountingSubscriber<>(
                        HttpResponse.BodySubscribers.ofFile(partial), progress, total);
            };
            HttpResponse<Path> response = exchange(authorised(path).GET().build(), handler);
            if (response.statusCode() != 200) {
                throw refused(response.statusCode(), refusal[0]);
            }
            try {
                Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(partial);
        }
    }

    /** A JSON object made from a record, to add fields such as the version. */
    static ObjectNode object(Object value) {
        return JSON.valueToTree(value);
    }

    private HttpRequest.Builder withBody(String method, String path, Object body) {
        HttpRequest.Builder request = request(path);
        if (body == null) {
            return request.method(method, HttpRequest.BodyPublishers.noBody());
        }
        try {
            return request.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofByteArray(JSON.writeValueAsBytes(body)));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot write the request", e);
        }
    }

    private HttpRequest.Builder request(String path) {
        return authorised(path).timeout(TIMEOUT);
    }

    private HttpRequest.Builder authorised(String path) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl + path));
        if (session.token() != null) {
            request.header("Authorization", "Bearer " + session.token());
        }
        if (session.group() != null) {
            request.header("X-Group-Id", session.group().toString());
        }
        return request;
    }

    private HttpResponse<byte[]> send(HttpRequest.Builder request) {
        HttpResponse<byte[]> response = exchange(request.build(), HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() / 100 != 2) {
            throw refused(response.statusCode(), response.body());
        }
        return response;
    }

    private <T> HttpResponse<T> exchange(HttpRequest request, HttpResponse.BodyHandler<T> handler) {
        try {
            return http.send(request, handler);
        } catch (HttpTimeoutException e) {
            throw new ApiException(0, "The " + name + " at " + baseUrl + " did not answer in time", null, e);
        } catch (ConnectException e) {
            throw new ApiException(0, "Cannot connect to the " + name + " at " + baseUrl
                    + ". Is it running?", null, e);
        } catch (IOException e) {
            throw new ApiException(0, "The connection to the " + name + " failed"
                    + (e.getMessage() == null ? "" : ": " + e.getMessage()), null, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(0, "The request was interrupted", null, e);
        }
    }

    /** The server's explanation, if it sent one. */
    private ApiException refused(int status, byte[] body) {
        String message = "The " + name + " answered with status " + status;
        String field = null;
        try {
            JsonNode problem = body == null ? null : JSON.readTree(body);
            if (problem != null && problem.hasNonNull("detail")) {
                message = problem.get("detail").asText();
                field = problem.hasNonNull("field") ? problem.get("field").asText() : null;
            }
        } catch (IOException notJson) {
            // The general message will do.
        }
        return new ApiException(status, message, field, null);
    }

    private <T> T read(HttpResponse<byte[]> response, Class<T> type) {
        try {
            return JSON.readValue(response.body(), type);
        } catch (IOException e) {
            throw new ApiException(response.statusCode(), "The " + name + " sent an answer this program "
                    + "cannot read. Is the address right, and are both up to date?", null, e);
        }
    }
}
