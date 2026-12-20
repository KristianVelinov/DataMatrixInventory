package com.inventory.api.item.http;

import com.inventory.api.item.domain.Item;
import com.inventory.api.item.domain.ItemDetails;
import java.time.Instant;

/** Public JSON form of an item, independent of the domain and table layout. */
record ItemResponse(
        String id,
        String title,
        String description,
        String category,
        String manufacturer,
        int quantity,
        String notes,
        PurchaseBody purchase,
        PlacementBody placement,
        boolean archived,
        Instant archivedAt,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    static ItemResponse from(Item item) {
        ItemDetails details = item.details();
        return new ItemResponse(
                item.id().value(),
                details.title(),
                details.description(),
                details.category(),
                details.manufacturer(),
                details.quantity(),
                details.notes(),
                PurchaseBody.from(details.purchase()),
                PlacementBody.from(details.placement()),
                item.isArchived(),
                item.archivedAt(),
                item.createdAt(),
                item.updatedAt(),
                item.version());
    }
}
