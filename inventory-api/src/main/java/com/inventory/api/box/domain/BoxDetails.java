package com.inventory.api.box.domain;

import com.inventory.common.validation.Texts;

/** Everything about a box that its owner can edit. An instance is always valid. */
public record BoxDetails(String name, String description, String location) {

    public BoxDetails {
        name = Texts.required(name, "name", 200);
        description = Texts.optional(description, "description", 4000);
        location = Texts.optional(location, "location", 200);
    }

    public BoxDetails withLocation(String newLocation) {
        return new BoxDetails(name, description, newLocation);
    }
}
