package com.inventory.client.model;

import java.time.Instant;
import java.util.List;

/** @param token only in the answer to signing up or in; otherwise {@code null} */
public record SessionInfo(String token, User user, List<GroupRef> groups, Instant expiresAt) {

    @Override
    public String toString() {
        return "SessionInfo[" + user + "]";
    }
}
