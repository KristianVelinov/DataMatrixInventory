package com.inventory.common.http;

import com.inventory.common.auth.Caller;
import com.inventory.common.auth.GroupId;
import com.inventory.common.error.InvalidValueException;
import com.inventory.common.json.Json;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** What a handler is allowed to see of an incoming request. */
public final class Request {

    static final int MAX_BODY_BYTES = 1024 * 1024;

    private final Map<String, String> pathParams;
    private final Map<String, String> queryParams;
    private final String contentType;
    private final InputStream body;
    private final Json json;
    private final Caller caller;

    Request(
            Map<String, String> pathParams,
            String rawQuery,
            String contentType,
            InputStream body,
            Json json,
            Caller caller) {
        this.caller = caller;
        this.pathParams = pathParams;
        this.queryParams = parseQuery(rawQuery);
        this.contentType = contentType;
        this.body = body;
        this.json = json;
    }

    /** Who is calling, checked according to the route's {@link Access}. */
    public Caller caller() {
        return caller;
    }

    /** The group a group route is about; the caller is a member of it. */
    public GroupId group() {
        return caller.group();
    }

    public String pathParam(String name) {
        String value = pathParams.get(name);
        if (value == null) {
            throw new IllegalStateException("The route has no path parameter " + name);
        }
        return value;
    }

    /** A query parameter, or empty when it is absent or blank. */
    public Optional<String> query(String name) {
        return Optional.ofNullable(queryParams.get(name)).filter(value -> !value.isBlank());
    }

    public int queryInt(String name, int defaultValue) {
        Optional<String> raw = query(name);
        if (raw.isEmpty()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(raw.get());
        } catch (NumberFormatException e) {
            throw new InvalidValueException(name, "must be a whole number");
        }
    }

    /** The Content-Type header as sent, if any. */
    public Optional<String> contentType() {
        return Optional.ofNullable(contentType).filter(value -> !value.isBlank());
    }

    /** Reads the JSON body. A body can be read only once. */
    public <T> T body(Class<T> type) throws IOException {
        return body(type, MAX_BODY_BYTES);
    }

    /** Like {@link #body(Class)} for endpoints that accept more than the usual 1 MB. */
    public <T> T body(Class<T> type, int maxBytes) throws IOException {
        requireMediaType("application/json");
        return json.read(limited(maxBytes), type);
    }

    /** The JSON body, or empty when the request has none. */
    public <T> Optional<T> optionalBody(Class<T> type) throws IOException {
        byte[] bytes = limited(MAX_BODY_BYTES);
        if (bytes.length == 0) {
            return Optional.empty();
        }
        requireMediaType("application/json");
        return Optional.of(json.read(bytes, type));
    }

    /** A {@code text/plain} body read as UTF-8. */
    public String textBody() throws IOException {
        requireMediaType("text/plain");
        return new String(limited(MAX_BODY_BYTES), StandardCharsets.UTF_8);
    }

    /** The raw body, for uploads. The caller must enforce a size limit. */
    public InputStream bodyStream() {
        return body;
    }

    private void requireMediaType(String expected) {
        if (contentType == null
                || !contentType.split(";", 2)[0].strip().toLowerCase(Locale.ROOT).equals(expected)) {
            throw new HttpException(415, "Content-Type must be " + expected);
        }
    }

    private byte[] limited(int maxBytes) throws IOException {
        byte[] bytes = body.readNBytes(maxBytes + 1);
        if (bytes.length > maxBytes) {
            throw new HttpException(413, "The request body is too large");
        }
        return bytes;
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> result = new LinkedHashMap<>();
        if (rawQuery == null) {
            return result;
        }
        for (String pair : rawQuery.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            String[] parts = pair.split("=", 2);
            String name = decode(parts[0]);
            if (result.putIfAbsent(name, parts.length > 1 ? decode(parts[1]) : "") != null) {
                throw new HttpException(400, "Query parameter given more than once: " + name);
            }
        }
        return result;
    }

    private static String decode(String value) {
        try {
            String decoded = URLDecoder.decode(value, StandardCharsets.UTF_8);
            if (decoded.indexOf('\0') >= 0) {
                throw new HttpException(400, "The query string contains the NUL character");
            }
            return decoded;
        } catch (IllegalArgumentException e) {
            throw new HttpException(400, "The query string is not correctly encoded");
        }
    }
}
