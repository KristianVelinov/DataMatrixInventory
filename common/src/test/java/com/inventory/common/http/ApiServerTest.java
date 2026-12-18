package com.inventory.common.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ApiServerTest {

    record Echo(String text, Integer number) {
    }

    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static ApiServer server;

    @BeforeAll
    static void start() throws IOException {
        HttpModule module = router -> router
                .post("/echo", Access.PUBLIC, request -> Response.ok(request.body(Echo.class)))
                .get("/protected", request -> Response.ok("secret"))
                .get("/boom", Access.PUBLIC, request -> {
                    throw new IllegalStateException("secret internal detail");
                });
        server = new ApiServer(
                new InetSocketAddress("127.0.0.1", 0), List.of(module), AccessGuard.publicOnly());
        server.start();
    }

    @AfterAll
    static void stop() {
        server.close();
    }

    @Test
    void roundTripsJsonIncludingCyrillic() throws Exception {
        HttpResponse<String> response = post("application/json; charset=utf-8", "{\"text\":\"Кутия\",\"number\":3}");

        assertEquals(200, response.statusCode());
        assertEquals("{\"text\":\"Кутия\",\"number\":3}", response.body());
    }

    @Test
    void rejectsBadBodies() throws Exception {
        assertEquals(415, post("text/plain", "{}").statusCode());
        assertEquals(400, post("application/json", "").statusCode());
        assertEquals(400, post("application/json", "null").statusCode());
        assertEquals(400, post("application/json", "[]").statusCode());
        assertEquals(400, post("application/json", "{broken").statusCode());
        assertEquals(400, post("application/json", "{} {}").statusCode());
        assertEquals(413, post("application/json", " ".repeat(Request.MAX_BODY_BYTES + 1)).statusCode());
    }

    @Test
    void namesTheOffendingField() throws Exception {
        for (String body : List.of("{\"number\":1.5}", "{\"number\":\"1\"}")) {
            HttpResponse<String> response = post("application/json", body);
            assertEquals(400, response.statusCode(), body);
            assertTrue(response.body().contains("\"field\":\"number\""), response.body());
        }
        assertTrue(post("application/json", "{\"nubmer\":1}").body().contains("\"field\":\"nubmer\""));
    }

    @Test
    void routesAreProtectedUnlessTheySayOtherwise() throws Exception {
        HttpResponse<String> response = CLIENT.send(
                HttpRequest.newBuilder(uri("/protected")).build(), HttpResponse.BodyHandlers.ofString());

        assertEquals(403, response.statusCode());
        assertFalse(response.body().contains("secret"));
    }

    @Test
    void hidesInternalErrors() throws Exception {
        HttpResponse<String> response = CLIENT.send(
                HttpRequest.newBuilder(uri("/boom")).build(), HttpResponse.BodyHandlers.ofString());

        assertEquals(500, response.statusCode());
        assertEquals("application/problem+json", response.headers().firstValue("Content-Type").orElseThrow());
        assertFalse(response.body().contains("secret"));
    }

    private static HttpResponse<String> post(String contentType, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri("/echo"))
                .header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static URI uri(String path) {
        return URI.create("http://127.0.0.1:" + server.port() + path);
    }
}
