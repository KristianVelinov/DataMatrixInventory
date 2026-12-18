package com.inventory.common.auth;

import com.inventory.common.error.InvalidValueException;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/** The group that owns records. Every box, item and document belongs to exactly one. */
public record GroupId(UUID value) {

    private static final Pattern FORMAT = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    public GroupId {
        Objects.requireNonNull(value, "value");
    }

    public static GroupId parse(String text) {
        // UUID.fromString alone also accepts shortened groups.
        if (text == null || !FORMAT.matcher(text).matches()) {
            throw new InvalidValueException("groupId", "must be a UUID");
        }
        return new GroupId(UUID.fromString(text));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
