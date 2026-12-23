package com.inventory.client;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Builds a path with an encoded query string, leaving out empty parameters. */
final class Query {

    private final StringBuilder text;
    private char separator = '?';

    private Query(String path) {
        this.text = new StringBuilder(path);
    }

    static Query of(String path) {
        return new Query(path);
    }

    Query add(String name, Object value) {
        if (value != null && !value.toString().isBlank()) {
            text.append(separator).append(name).append('=').append(encode(value.toString()));
            separator = '&';
        }
        return this;
    }

    /** One path segment, safe whatever the user typed. */
    static String segment(Object value) {
        String text = String.valueOf(value);
        // Dots alone would be read as "this folder" or "the folder above".
        return text.matches("\\.+") ? text.replace(".", "%2E") : encode(text);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    @Override
    public String toString() {
        return text.toString();
    }
}
