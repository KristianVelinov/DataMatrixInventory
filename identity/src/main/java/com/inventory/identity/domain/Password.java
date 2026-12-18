package com.inventory.identity.domain;

import com.inventory.common.error.InvalidValueException;

/** A password that is being set. Length is what matters; no character rules. */
public record Password(String value) {

    public static final int MIN_LENGTH = 8;
    /** Hashing an enormous input would only waste time. */
    public static final int MAX_LENGTH = 128;

    public Password {
        if (value == null || value.codePointCount(0, value.length()) < MIN_LENGTH) {
            throw new InvalidValueException("password", "must be at least " + MIN_LENGTH + " characters");
        }
        if (value.length() > MAX_LENGTH) {
            throw new InvalidValueException("password", "must be at most " + MAX_LENGTH + " characters");
        }
        if (value.isBlank()) {
            throw new InvalidValueException("password", "must not consist of spaces only");
        }
    }

    /** A new password for this account. */
    public static Password forAccount(String value, Username username, String field) {
        try {
            Password password = new Password(value);
            if (password.value().equalsIgnoreCase(username.value())) {
                throw new InvalidValueException("password", "must differ from the username");
            }
            return password;
        } catch (InvalidValueException e) {
            // Report the field the client actually sent.
            throw new InvalidValueException(field, e.getMessage().substring("password ".length()));
        }
    }

    @Override
    public String toString() {
        return "Password[hidden]";
    }
}
