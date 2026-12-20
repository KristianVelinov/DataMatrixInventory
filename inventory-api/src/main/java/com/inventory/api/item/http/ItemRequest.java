package com.inventory.api.item.http;

import com.inventory.api.item.domain.ItemDetails;
import com.inventory.common.error.InvalidValueException;

/**
 * Body of create and update requests.
 *
 * @param version only for updates: the version the client last read
 */
record ItemRequest(
        String title,
        String description,
        String category,
        String manufacturer,
        Integer quantity,
        String notes,
        PurchaseBody purchase,
        PlacementBody placement,
        Long version) {

    ItemDetails toDetails() {
        if (quantity == null) {
            throw new InvalidValueException("quantity", "is required");
        }
        if (purchase == null) {
            throw new InvalidValueException("purchase.price", "is required");
        }
        return new ItemDetails(
                title,
                description,
                category,
                manufacturer,
                quantity,
                notes,
                purchase.toDomain(),
                placement == null ? null : placement.toDomain());
    }
}
