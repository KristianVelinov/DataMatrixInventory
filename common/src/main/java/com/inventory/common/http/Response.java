package com.inventory.common.http;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** A response before serialisation. A {@code null} body sends no content. */
public record Response(int status, Map<String, String> headers, Object body) {

    public static Response ok(Object body) {
        return new Response(200, Map.of(), body);
    }

    public static Response created(String location, Object body) {
        return new Response(201, Map.of("Location", location), body);
    }

    /**
     * A file to be saved by the client. Browsers are told never to display it, so an uploaded
     * HTML or SVG file cannot run scripts in this service's origin.
     */
    public static Response download(String fileName, Download content) {
        String ascii = fileName.replaceAll("[^A-Za-z0-9._-]", "_");
        String utf8 = URLEncoder.encode(fileName, StandardCharsets.UTF_8)
                .replace("+", "%20")
                .replace("*", "%2A");
        return new Response(200, Map.of(
                "Content-Disposition", "attachment; filename=\"" + ascii + "\"; filename*=UTF-8''" + utf8,
                "X-Content-Type-Options", "nosniff"), content);
    }

    public static Response noContent() {
        return new Response(204, Map.of(), null);
    }
}
