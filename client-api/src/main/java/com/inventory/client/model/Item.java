package com.inventory.client.model;

import java.time.Instant;

public record Item(
        String id,
        String title,
        String description,
        String category,
        String manufacturer,
        int quantity,
        String notes,
        Purchase purchase,
        Placement placement,
        boolean archived,
        Instant archivedAt,
        Instant createdAt,
        Instant updatedAt,
        long version) {
}
