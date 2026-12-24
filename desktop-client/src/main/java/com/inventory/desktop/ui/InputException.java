package com.inventory.desktop.ui;

/** Something typed into a form cannot be turned into a request. */
public final class InputException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String field;

    public InputException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String field() {
        return field;
    }
}
