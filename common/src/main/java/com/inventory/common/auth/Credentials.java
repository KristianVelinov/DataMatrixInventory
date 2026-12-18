package com.inventory.common.auth;

import java.util.Map;
import java.util.Objects;

/**
 * A caller's token and chosen group, kept so a service can call another one on their behalf.
 * The other service then applies its own checks.
 */
public record Credentials(String token, GroupId group) {

    public Credentials {
        Objects.requireNonNull(token, "token");
        Objects.requireNonNull(group, "group");
    }

    public Map<String, String> headers() {
        return Map.of(
                AuthHeaders.AUTHORIZATION, AuthHeaders.BEARER + token,
                AuthHeaders.GROUP, group.toString());
    }

    /** Keeps the token out of logs. */
    @Override
    public String toString() {
        return "Credentials[group=" + group + "]";
    }
}
