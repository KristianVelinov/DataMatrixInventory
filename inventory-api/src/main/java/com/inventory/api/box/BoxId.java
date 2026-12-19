package com.inventory.api.box;

import com.inventory.common.error.InvalidValueException;
import java.util.regex.Pattern;

/** Permanent identifier printed on a box label, e.g. {@code B0000001}. */
public record BoxId(String value) {

    private static final Pattern FORMAT = Pattern.compile("B[0-9]{7}");

    public BoxId {
        if (value == null || !FORMAT.matcher(value).matches()) {
            throw new InvalidValueException("boxId", "must be B followed by 7 digits");
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
