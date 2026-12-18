package com.inventory.identity.domain;

import com.inventory.common.validation.Texts;
import java.util.Objects;
import java.util.UUID;

/** An account, without its password. */
public record User(UUID id, Username username, String displayName) {

    public User {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(username, "username");
        displayName = displayName(displayName);
    }

    public static String displayName(String value) {
        return Texts.required(value, "displayName", 100);
    }
}
