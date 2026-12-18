package com.inventory.common.error;

/**
 * Base class for expected failures. Its message is shown to API clients, so it must not
 * contain internal details. New subclasses need no change to the HTTP error handling.
 */
public class DomainException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final ErrorType type;

    public DomainException(ErrorType type, String message) {
        super(message);
        this.type = type;
    }

    public DomainException(ErrorType type, String message, Throwable cause) {
        super(message, cause);
        this.type = type;
    }

    public ErrorType type() {
        return type;
    }
}
