package com.inventory.common.http;

import java.util.Map;

/** A failure that only exists at the HTTP level, such as an unknown route. */
public final class HttpException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int status;
    private final transient Map<String, String> headers;

    public HttpException(int status, String detail) {
        this(status, detail, Map.of());
    }

    public HttpException(int status, String detail, Map<String, String> headers) {
        super(detail);
        this.status = status;
        this.headers = Map.copyOf(headers);
    }

    public int status() {
        return status;
    }

    public Map<String, String> headers() {
        return headers;
    }
}
