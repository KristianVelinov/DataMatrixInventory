package com.inventory.api.item.domain;

import com.inventory.common.error.InvalidValueException;
import com.inventory.common.validation.Texts;

/** Everything about an item that its owner can edit. An instance is always valid. */
public record ItemDetails(
        String title,
        String description,
        String category,
        String manufacturer,
        int quantity,
        String notes,
        Purchase purchase,
        Placement placement) {

    public ItemDetails {
        title = Texts.required(title, "title", 200);
        description = Texts.optional(description, "description", 4000);
        category = Texts.optional(category, "category", 100);
        manufacturer = Texts.optional(manufacturer, "manufacturer", 150);
        if (quantity < 1) {
            throw new InvalidValueException("quantity", "must be at least 1");
        }
        notes = Texts.optional(notes, "notes", 4000);
        if (purchase == null) {
            throw new InvalidValueException("purchase", "is required");
        }
        placement = placement == null ? Placement.unknown() : placement;
    }

    public ItemDetails withPlacement(Placement newPlacement) {
        return new ItemDetails(title, description, category, manufacturer, quantity, notes, purchase, newPlacement);
    }
}
