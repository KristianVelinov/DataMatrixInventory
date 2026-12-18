package com.inventory.identity.domain;

import com.inventory.common.auth.Role;
import java.time.Instant;
import java.util.UUID;

/** A person in a group, as the other members see them. */
public record Member(UUID userId, Username username, String displayName, Role role, Instant joinedAt) {
}
