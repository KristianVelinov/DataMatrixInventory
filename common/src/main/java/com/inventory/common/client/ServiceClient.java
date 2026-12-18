package com.inventory.common.client;

import com.inventory.common.json.Json;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/** HTTP + JSON calls from one of our services to another. Thread-safe. */
public final class ServiceClient {

    /** Any answer below status 500. */
    public record Reply(int status, byte[] body) {
    }

    private final String name;
    private final String baseUrl;
    private final Duration timeout;
    private final Map<String, String> headers;
    private final Json json;
    private final HttpClient http;

    /**
     * @param name    how error messages call the other service
     * @param baseUrl for example {@code http://127.0.0.1:8081}
     * @param timeout longest wait for a reply
     */
    public ServiceClient(String name, String baseUrl, Duration timeout) {
        URI uri = URI.create(baseUrl);
        if (uri.getHost() == null || !uri.getScheme().matches("https?")) {
            throw new IllegalStateException("Not a valid URL for the " + name + ": " + baseUrl);
        }
        this.name = name;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.timeout = timeout;
        this.headers = Map.of();
        this.json = new Json();
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .proxy(HttpClient.Builder.NO_PROXY)
                .connectTimeout(Duration.ofSeconds(1))
                .build();
    }

    private ServiceClient(ServiceClient base, Map<String, String> headers) {
        this.name = base.name;
        this.baseUrl = base.baseUrl;
        this.timeout = base.timeout;
        this.json = base.json;
        this.http = base.http;
        this.headers = Map.copyOf(headers);
    }

    /** The same client sending these headers too. Cheap: connections are shared. */
    public ServiceClient with(Map<String, String> additional) {
        Map<String, String> all = new HashMap<>(headers);
        all.putAll(additional);
        return new ServiceClient(this, all);
    }

    public Reply get(String path) {
        return send(request(path).GET());
    }

    public Reply put(String path) {
        return send(request(path).PUT(HttpRequest.BodyPublishers.noBody()));
    }

    public Reply put(String path, Object body) {
        return send(request(path)
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofByteArray(json.write(body))));
    }

    public Reply delete(String path) {
        return send(request(path).DELETE());
    }

    /** Reads a successful reply, treating any other status as a failure of the service. */
    public <T> T expect(Reply reply, Class<T> type) {
        requireSuccess(reply);
        return json.readReply(reply.body(), type);
    }

    public void requireSuccess(Reply reply) {
        if (reply.status() / 100 != 2) {
            throw unexpected(reply);
        }
    }

    public ServiceUnavailableException unexpected(Reply reply) {
        return new ServiceUnavailableException(name, "it answered with status " + reply.status(), null);
    }

    private HttpRequest.Builder request(String path) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl + path)).timeout(timeout);
        headers.forEach(request::header);
        return request;
    }

    private Reply send(HttpRequest.Builder request) {
        try {
            HttpResponse<byte[]> response = http.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
            Reply reply = new Reply(response.statusCode(), response.body());
            if (reply.status() >= 500) {
                throw unexpected(reply);
            }
            return reply;
        } catch (IOException e) {
            throw new ServiceUnavailableException(name, "it cannot be reached at " + baseUrl, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceUnavailableException(name, "the call was interrupted", e);
        }
    }
}
