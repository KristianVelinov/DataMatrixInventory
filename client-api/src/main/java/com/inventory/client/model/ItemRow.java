package com.inventory.client.model;

import java.math.BigDecimal;
import java.time.Instant;

/** One row of an item list; {@code location} is where the item actually is. */
public record ItemRow(
        String id,
        String title,
        String category,
        String manufacturer,
        int quantity,
        BigDecimal price,
        String boxId,
        String boxName,
        String location,
        boolean archived,
        Instant updatedAt) {
}
