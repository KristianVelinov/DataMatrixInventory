package com.inventory.identity.domain;

import com.inventory.common.error.InvalidValueException;
import java.util.Locale;
import java.util.regex.Pattern;

/** What a person signs in with. Not case-sensitive. */
public record Username(String value) {

    private static final Pattern FORMAT = Pattern.compile("[a-z0-9][a-z0-9._-]{2,31}");

    public Username {
        // Locale.ROOT: a Turkish system would otherwise turn I into a dotless i.
        value = value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
        if (!FORMAT.matcher(value).matches()) {
            throw new InvalidValueException("username",
                    "must be 3 to 32 Latin letters, digits, dots, dashes or underscores, "
                            + "starting with a letter or digit");
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
