package com.inventory.client;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/** A service on the local machine that gives the same answer to every request and keeps the last request. */
final class FakeService implements AutoCloseable {

    /** What the service answers. */
    record Reply(int status, String contentType, byte[] body) {

        static Reply json(int status, String json) {
            return new Reply(status, "application/json", json.getBytes(StandardCharsets.UTF_8));
        }

        static Reply text(int status, String text) {
            return new Reply(status, "text/html", text.getBytes(StandardCharsets.UTF_8));
        }

        static Reply bytes(int status, byte[] content) {
            return new Reply(status, "application/octet-stream", content);
        }

        static Reply empty(int status) {
            return new Reply(status, null, new byte[0]);
        }
    }

    private final HttpServer server;
    private volatile Headers lastHeaders = new Headers();
    private volatile byte[] lastBody = new byte[0];

    FakeService(Reply reply) throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            lastHeaders = exchange.getRequestHeaders();
            lastBody = exchange.getRequestBody().readAllBytes();
            if (reply.contentType() != null) {
                exchange.getResponseHeaders().set("Content-Type", reply.contentType());
            }
            boolean hasBody = reply.body().length > 0;
            exchange.sendResponseHeaders(reply.status(), hasBody ? reply.body().length : -1);
            if (hasBody) {
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(reply.body());
                }
            }
            exchange.close();
        });
        server.start();
    }

    String address() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** A header of the last request, or {@code null}. */
    String header(String name) {
        return lastHeaders.getFirst(name);
    }

    byte[] lastBody() {
        return lastBody;
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
