package com.inventory.client.model;

import java.time.Instant;
import java.util.UUID;

public record Member(UUID userId, String username, String displayName, String role, Instant joinedAt) {
}
