package com.inventory.common.error;

/** A single input value breaks a rule. */
public final class InvalidValueException extends DomainException {

    private static final long serialVersionUID = 1L;

    private final String field;

    public InvalidValueException(String field, String problem) {
        super(ErrorType.INVALID, field + " " + problem);
        this.field = field;
    }

    public String field() {
        return field;
    }
}
