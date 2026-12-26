package com.inventory.system;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inventory.api.InventoryApi;
import com.inventory.client.ServerAddresses;
import com.inventory.common.config.Config;
import com.inventory.documents.DocumentApi;
import com.inventory.scanner.ScannerGateway;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.BindException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/** All three services on free ports, talking to each other over real HTTP. */
final class Services implements AutoCloseable {

    static final int MAX_FILE_MB = 1;
    static final String SERVICE_KEY = "key-used-only-by-the-system-tests";
    static final String PASSWORD = "test-password";

    /** Who a request is sent as. Either part may be {@code null}. */
    record Session(String token, String group) {

        static final Session NOBODY = new Session(null, null);

        Session in(String otherGroup) {
            return new Session(token, otherGroup);
        }
    }

    /** An answer of a service. */
    record Answer(int status, Map<String, java.util.List<String>> headers, byte[] body) {

        JsonNode json() {
            try {
                return JSON.readTree(body);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        String text() {
            return new String(body, StandardCharsets.UTF_8);
        }

        String header(String name) {
            return headers.getOrDefault(name.toLowerCase(java.util.Locale.ROOT), java.util.List.of())
                    .stream().findFirst().orElse(null);
        }
    }

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Set<Integer> CHOSEN = ConcurrentHashMap.newKeySet();

    private final HttpClient client = HttpClient.newHttpClient();
    private final String url = System.getenv("INVENTORY_TEST_DB_URL");
    private final String user = System.getenv().getOrDefault("INVENTORY_TEST_DB_USER", "inventory");
    private final String password = System.getenv().getOrDefault("INVENTORY_TEST_DB_PASSWORD", "inventory");

    final Path stickerFile;
    final Path documentDirectory;
    private final int inventoryPort = freePort();
    private final int gatewayPort = freePort();
    private final int documentPort = freePort();

    private InventoryApi inventory;
    private ScannerGateway gateway;
    private DocumentApi documents;
    private Session session = Session.NOBODY;

    Services(Path directory) throws IOException {
        if (!url.split("\\?", 2)[0].endsWith("_test")) {
            throw new IllegalStateException("Refusing to wipe a database whose name does not end in _test");
        }
        stickerFile = directory.resolve("stickers.txt");
        documentDirectory = directory.resolve("documents");
        startInventory();
        startGateway();
        startDocuments();
    }

    void startInventory() throws IOException {
        inventory = InventoryApi.start(new Config(Map.of(
                "INVENTORY_PORT", Integer.toString(inventoryPort),
                "INVENTORY_DB_URL", url,
                "INVENTORY_DB_USER", user,
                "INVENTORY_DB_PASSWORD", password,
                "SCANNER_GATEWAY_URL", "http://127.0.0.1:" + gatewayPort,
                "SERVICE_KEY", SERVICE_KEY)));
    }

    void stopInventory() {
        if (inventory != null) {
            inventory.close();
            inventory = null;
        }
    }

    void startGateway() throws IOException {
        gateway = ScannerGateway.start(new Config(Map.of(
                "SCANNER_PORT", Integer.toString(gatewayPort),
                "SCANNER_STICKER_FILE", stickerFile.toString(),
                "SERVICE_KEY", SERVICE_KEY,
                "INVENTORY_API_URL", "http://127.0.0.1:" + inventoryPort)));
    }

    void stopGateway() {
        if (gateway != null) {
            gateway.close();
            gateway = null;
        }
    }

    private void startDocuments() throws IOException {
        documents = DocumentApi.start(new Config(Map.of(
                "DOCUMENT_PORT", Integer.toString(documentPort),
                "DOCUMENT_DB_URL", url,
                "DOCUMENT_DB_USER", user,
                "DOCUMENT_DB_PASSWORD", password,
                "DOCUMENT_STORE_DIR", documentDirectory.toString(),
                "DOCUMENT_MAX_FILE_MB", Integer.toString(MAX_FILE_MB),
                "INVENTORY_API_URL", "http://127.0.0.1:" + inventoryPort)));
    }

    void wipeDatabase() throws SQLException {
        try (Connection connection = DriverManager.getConnection(url, user, password);
                Statement statement = connection.createStatement()) {
            // Everything else refers to one of these two.
            statement.execute("TRUNCATE users, account_groups CASCADE");
        }
    }

    /** The addresses of the running services, for the client library. */
    ServerAddresses addresses() {
        return new ServerAddresses(
                "http://127.0.0.1:" + inventoryPort,
                "http://127.0.0.1:" + gatewayPort,
                "http://127.0.0.1:" + documentPort);
    }

    /** Sends the following requests as this session. */
    void actAs(Session next) {
        session = next;
    }

    Session session() {
        return session;
    }

    /** A new account without a group. The current session stays as it was. */
    Session signUp(String username) throws IOException, InterruptedException {
        Session before = session;
        session = Session.NOBODY;
        Answer answer = inventory("POST", "/api/v1/auth/signup",
                "{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}");
        session = before;
        if (answer.status() != 201) {
            throw new AssertionError("sign-up failed: " + answer.text());
        }
        return new Session(answer.json().get("token").asText(), null);
    }

    /** A new account that owns a new group. The current session stays as it was. */
    Session signUpWithGroup(String username) throws IOException, InterruptedException {
        Session before = session;
        session = signUp(username);
        Answer answer = inventory("POST", "/api/v1/groups", "{\"name\":\"Group of " + username + "\"}");
        Session result = session.in(answer.status() == 201 ? answer.json().get("id").asText() : null);
        session = before;
        if (result.group() == null) {
            throw new AssertionError("no group: " + answer.text());
        }
        return result;
    }

    /** A call as someone else, without changing the current session; safe to use concurrently. */
    Answer inventoryAs(Session who, String method, String path, String json)
            throws IOException, InterruptedException {
        return send(inventoryPort, method, path, "application/json", bytes(json), headersOf(who));
    }

    /** A call to the gateway as the inventory service would make it. */
    Answer gatewayInternal(String method, String path, String json) throws IOException, InterruptedException {
        return send(gatewayPort, method, path, "application/json", bytes(json),
                Map.of("X-Service-Key", SERVICE_KEY));
    }

    Answer inventory(String method, String path, String json) throws IOException, InterruptedException {
        return send(inventoryPort, method, path, "application/json", bytes(json));
    }

    Answer gateway(String method, String path, String json) throws IOException, InterruptedException {
        return send(gatewayPort, method, path, "application/json", bytes(json));
    }

    Answer gatewayText(String path, String text) throws IOException, InterruptedException {
        return send(gatewayPort, "POST", path, "text/plain", bytes(text));
    }

    Answer documents(String method, String path, String json) throws IOException, InterruptedException {
        return send(documentPort, method, path, "application/json", bytes(json));
    }

    Answer upload(String query, String contentType, byte[] content) throws IOException, InterruptedException {
        return send(documentPort, "POST", "/api/v1/documents/files?" + query, contentType, content);
    }

    private static byte[] bytes(String text) {
        return text == null ? null : text.getBytes(StandardCharsets.UTF_8);
    }

    private Answer send(int port, String method, String path, String contentType, byte[] body)
            throws IOException, InterruptedException {
        return send(port, method, path, contentType, body, headersOf(session));
    }

    private static Map<String, String> headersOf(Session who) {
        Map<String, String> headers = new HashMap<>();
        if (who.token() != null) {
            headers.put("Authorization", "Bearer " + who.token());
        }
        if (who.group() != null) {
            headers.put("X-Group-Id", who.group());
        }
        return headers;
    }

    private Answer send(
            int port, String method, String path, String contentType, byte[] body, Map<String, String> headers)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(java.time.Duration.ofSeconds(30))
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofByteArray(body));
        if (body != null) {
            request.header("Content-Type", contentType);
        }
        headers.forEach(request::header);
        HttpResponse<byte[]> response = client.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
        return new Answer(response.statusCode(), response.headers().map(), response.body());
    }

    /**
     * A port nobody listens on, taken from below the range that systems hand out to outgoing
     * connections: one from that range could be in use again before the service binds it.
     */
    private static int freePort() throws IOException {
        for (int attempt = 0; attempt < 200; attempt++) {
            int port = ThreadLocalRandom.current().nextInt(20_000, 30_000);
            if (CHOSEN.add(port)) {
                try (ServerSocket socket = new ServerSocket(port, 1, InetAddress.getLoopbackAddress())) {
                    return port;
                } catch (BindException taken) {
                    // Try another one.
                }
            }
        }
        throw new IOException("No free port found");
    }

    @Override
    public void close() {
        if (documents != null) {
            documents.close();
        }
        stopGateway();
        stopInventory();
        client.close();
    }
}
