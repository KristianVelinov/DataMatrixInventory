package com.inventory.client.model;

import java.time.Instant;

public record Box(
        String id,
        String name,
        String description,
        String location,
        long itemCount,
        long archivedItemCount,
        Instant createdAt,
        Instant updatedAt,
        long version) {
}
