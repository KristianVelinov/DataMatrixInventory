package com.inventory.common.http;

import com.inventory.common.auth.Caller;
import com.inventory.common.json.Json;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.System.Logger.Level;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** HTTP + JSON server on the JDK's built-in web server, one virtual thread per request. */
public final class ApiServer implements AutoCloseable {

    private static final System.Logger LOG = System.getLogger(ApiServer.class.getName());

    private final HttpServer server;
    private final ExecutorService executor;
    private final Router router = new Router();
    private final Json json = new Json();
    private final AccessGuard guard;
    private volatile long maxDrainBytes = 2L * Request.MAX_BODY_BYTES;

    public ApiServer(InetSocketAddress address, List<HttpModule> modules, AccessGuard guard) throws IOException {
        this.guard = guard;
        modules.forEach(module -> module.register(router));
        server = HttpServer.create(address, 0);
        executor = Executors.newVirtualThreadPerTaskExecutor();
        server.setExecutor(executor);
        server.createContext("/", this::handle);
    }

    /**
     * How much of a rejected request body is still read, 2 MB unless raised. A client that is
     * still sending would otherwise see a broken connection instead of the explanation.
     */
    public void drainRejectedUpTo(long bytes) {
        this.maxDrainBytes = bytes;
    }

    public void start() {
        server.start();
        LOG.log(Level.INFO, "Listening on {0}", server.getAddress());
    }

    /** The bound port, useful when port 0 asked the system to pick one. */
    public int port() {
        return server.getAddress().getPort();
    }

    @Override
    public void close() {
        server.stop(1);
        executor.close();
    }

    private void handle(HttpExchange exchange) {
        try (exchange) {
            Response response;
            try {
                response = dispatch(exchange);
            } catch (Exception e) {
                response = ErrorResponses.from(e);
            }
            if (response.status() >= 400) {
                drain(exchange.getRequestBody());
            }
            send(exchange, response);
        } catch (IOException e) {
            LOG.log(Level.DEBUG, "Client connection failed", e);
        } catch (RuntimeException e) {
            LOG.log(Level.ERROR, "Could not send a response", e);
        }
    }

    private Response dispatch(HttpExchange exchange) throws IOException {
        Router.Match match = router.match(exchange.getRequestMethod(), exchange.getRequestURI().getPath());
        // Before the body is looked at.
        Caller caller = guard.check(match.access(), exchange.getRequestHeaders()::getFirst);
        Request request = new Request(
                match.pathParams(),
                exchange.getRequestURI().getRawQuery(),
                exchange.getRequestHeaders().getFirst("Content-Type"),
                exchange.getRequestBody(),
                json,
                caller);
        return match.handler().handle(request);
    }

    private void send(HttpExchange exchange, Response response) throws IOException {
        if (response.body() instanceof Download download) {
            sendDownload(exchange, response, download);
            return;
        }
        response.headers().forEach(exchange.getResponseHeaders()::set);
        if (response.body() == null) {
            exchange.sendResponseHeaders(response.status(), -1);
            return;
        }
        byte[] bytes = json.write(response.body());
        if (!response.headers().containsKey("Content-Type")) {
            exchange.getResponseHeaders().set("Content-Type", "application/json");
        }
        exchange.sendResponseHeaders(response.status(), bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private void drain(InputStream body) {
        byte[] buffer = new byte[64 * 1024];
        long total = 0;
        try {
            for (int read = body.read(buffer); read >= 0 && total < maxDrainBytes; read = body.read(buffer)) {
                total += read;
            }
        } catch (IOException ignored) {
            // The original error is what matters.
        }
    }

    /** Streams a file without holding it in memory. */
    private void sendDownload(HttpExchange exchange, Response response, Download download) throws IOException {
        InputStream content;
        try {
            content = download.source().open();
        } catch (IOException | RuntimeException e) {
            // Nothing has been sent yet, so the client can still get a proper error.
            send(exchange, ErrorResponses.from(e));
            return;
        }
        try (content) {
            response.headers().forEach(exchange.getResponseHeaders()::set);
            exchange.getResponseHeaders().set("Content-Type", download.contentType());
            // For this API a length of 0 would mean "unknown"; -1 means "no body".
            exchange.sendResponseHeaders(response.status(), download.length() == 0 ? -1 : download.length());
            if (download.length() > 0) {
                try (OutputStream out = exchange.getResponseBody()) {
                    content.transferTo(out);
                }
            }
        }
    }
}
