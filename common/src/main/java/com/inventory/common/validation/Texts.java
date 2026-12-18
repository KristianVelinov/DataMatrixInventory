package com.inventory.common.validation;

import com.inventory.common.error.InvalidValueException;
import java.util.Arrays;
import java.util.List;

/** Normalisation and checks shared by all free-text fields. */
public final class Texts {

    private Texts() {
    }

    /** Returns the trimmed value, or {@code null} when it is missing or blank. */
    public static String optional(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.strip();
        if (trimmed.indexOf('\0') >= 0) {
            throw new InvalidValueException(field, "must not contain the NUL character");
        }
        // Half of a surrogate pair is not a character and cannot be stored as UTF-8.
        if (trimmed.codePoints().anyMatch(c -> c >= Character.MIN_SURROGATE && c <= Character.MAX_SURROGATE)) {
            throw new InvalidValueException(field, "contains an invalid character");
        }
        // Code points, not UTF-16 units, so the limit matches PostgreSQL's char_length().
        if (trimmed.codePointCount(0, trimmed.length()) > maxLength) {
            throw new InvalidValueException(field, "must be at most " + maxLength + " characters");
        }
        return trimmed;
    }

    /** The distinct words of a search text, at most {@code limit}. */
    public static List<String> words(String text, int limit) {
        return text == null || text.isBlank()
                ? List.of()
                : Arrays.stream(text.strip().split("(?U)\\s+")).distinct().limit(limit).toList();
    }

    public static String required(String value, String field, int maxLength) {
        String result = optional(value, field, maxLength);
        if (result == null) {
            throw new InvalidValueException(field, "is required");
        }
        return result;
    }
}
