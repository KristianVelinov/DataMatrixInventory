package com.inventory.client.model;

/** Where an item is: in a box, or on its own at a location. */
public record Placement(String boxId, String location) {

    public static final Placement NOWHERE = new Placement(null, null);

    public static Placement inBox(String boxId) {
        return new Placement(boxId, null);
    }

    public static Placement at(String location) {
        return new Placement(null, location);
    }
}
