package com.inventory.common.auth;

/** The request headers that carry identity. */
public final class AuthHeaders {

    /** {@code Bearer <session token>} */
    public static final String AUTHORIZATION = "Authorization";
    /** Which of the caller's groups the request is about. */
    public static final String GROUP = "X-Group-Id";
    /** Proves that a call comes from another of our services. */
    public static final String SERVICE_KEY = "X-Service-Key";

    public static final String BEARER = "Bearer ";

    private AuthHeaders() {
    }
}
