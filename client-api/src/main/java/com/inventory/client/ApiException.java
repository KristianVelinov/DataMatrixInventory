package com.inventory.client;

/** A request that did not succeed. The message is meant to be shown to the user. */
public final class ApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int status;
    private final String field;

    public ApiException(int status, String message, String field, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.field = field;
    }

    /** The HTTP status, or 0 if no answer was received. */
    public int status() {
        return status;
    }

    /** The input the server objected to, such as {@code purchase.date}, or {@code null}. */
    public String field() {
        return field;
    }

    /** The user has to sign in again. */
    public boolean isSignedOut() {
        return status == 401;
    }

    public boolean isForbidden() {
        return status == 403;
    }

    /** There is no such record, or it is not one of this group's. */
    public boolean isNotFound() {
        return status == 404;
    }

    /** Someone else changed the record, or the change breaks a rule about other data. */
    public boolean isConflict() {
        return status == 409;
    }
}
