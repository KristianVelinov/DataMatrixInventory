package com.inventory.documents.domain;

import com.inventory.common.error.InvalidValueException;
import java.util.regex.Pattern;

/**
 * The ID of an item, as the document service knows it. Deliberately not shared with the
 * inventory service: the two only agree on this text format.
 */
public record ItemId(String value) {

    private static final Pattern FORMAT = Pattern.compile("A[0-9]{7}");

    public ItemId {
        if (value == null || !FORMAT.matcher(value).matches()) {
            throw new InvalidValueException("itemId", "must be A followed by 7 digits");
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
