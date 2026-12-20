package com.inventory.api.item.domain;

import com.inventory.common.error.InvalidValueException;
import java.util.regex.Pattern;

/** Permanent identifier printed on an item label, e.g. {@code A0000001}. */
public record ItemId(String value) {

    private static final Pattern FORMAT = Pattern.compile("A[0-9]{7}");

    public ItemId {
        if (value == null || !FORMAT.matcher(value).matches()) {
            throw new InvalidValueException("id", "must be A followed by 7 digits");
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
