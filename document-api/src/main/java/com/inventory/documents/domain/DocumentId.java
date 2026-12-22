package com.inventory.documents.domain;

import com.inventory.common.error.InvalidValueException;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

public record DocumentId(UUID value) {

    private static final Pattern FORMAT = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    public DocumentId {
        Objects.requireNonNull(value, "value");
    }

    public static DocumentId parse(String text) {
        // UUID.fromString alone also accepts shortened groups.
        if (text == null || !FORMAT.matcher(text).matches()) {
            throw new InvalidValueException("documentId", "must be a UUID");
        }
        return new DocumentId(UUID.fromString(text));
    }

    public static DocumentId random() {
        return new DocumentId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
