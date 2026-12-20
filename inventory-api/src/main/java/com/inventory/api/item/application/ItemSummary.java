package com.inventory.api.item.application;

import com.inventory.api.box.BoxId;
import com.inventory.api.item.domain.ItemId;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * One row of an item list.
 *
 * @param location where the item actually is: the box's location if it is in a box
 */
public record ItemSummary(
        ItemId id,
        String title,
        String category,
        String manufacturer,
        int quantity,
        BigDecimal price,
        BoxId boxId,
        String boxName,
        String location,
        boolean archived,
        Instant updatedAt) {
}
