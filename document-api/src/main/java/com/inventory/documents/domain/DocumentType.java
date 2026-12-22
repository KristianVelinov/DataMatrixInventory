package com.inventory.documents.domain;

import com.inventory.common.error.InvalidValueException;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/** What a document is about. A new kind needs a constant here and a migration. */
public enum DocumentType {
    SPECIFICATION,
    MANUAL,
    WARRANTY,
    RECEIPT,
    PHOTO,
    OTHER;

    /** Accepts any letter case. */
    public static DocumentType parse(String text) {
        if (text == null || text.isBlank()) {
            throw new InvalidValueException("type", "is required");
        }
        try {
            return valueOf(text.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidValueException("type", "must be one of " + Arrays.stream(values())
                    .map(Enum::name)
                    .collect(Collectors.joining(", ")));
        }
    }
}
