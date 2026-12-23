package com.inventory.client.model;

/** The editable fields of an item. The server validates them. */
public record ItemInput(
        String title,
        String description,
        String category,
        String manufacturer,
        Integer quantity,
        String notes,
        Purchase purchase,
        Placement placement) {
}
