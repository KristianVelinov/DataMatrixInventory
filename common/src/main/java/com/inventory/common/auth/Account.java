package com.inventory.common.auth;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** A signed-in person and the groups they belong to. */
public record Account(UUID userId, String username, String displayName, Map<GroupId, Role> groups) {

    public Account {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(username, "username");
        groups = Map.copyOf(groups);
    }
}
