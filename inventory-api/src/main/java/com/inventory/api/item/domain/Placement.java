package com.inventory.api.item.domain;

import com.inventory.api.box.BoxId;
import com.inventory.common.error.InvalidValueException;
import com.inventory.common.validation.Texts;

/**
 * Where an item is: in a box, or stored on its own at a described location, or unknown.
 * A boxed item has no location of its own, so moving the box moves its contents.
 */
public record Placement(BoxId boxId, String location) {

    private static final Placement UNKNOWN = new Placement(null, null);

    public Placement {
        location = Texts.optional(location, "placement.location", 200);
        if (boxId != null && location != null) {
            throw new InvalidValueException("placement.location",
                    "must be empty for an item in a box, whose location is that of the box");
        }
    }

    public static Placement unknown() {
        return UNKNOWN;
    }

    public static Placement inBox(BoxId boxId) {
        return new Placement(boxId, null);
    }

    public static Placement at(String location) {
        return new Placement(null, location);
    }
}
