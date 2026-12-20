package com.inventory.api.item.http;

import com.inventory.api.box.BoxId;
import com.inventory.api.item.domain.Placement;

/** JSON form of a placement, used in requests and responses. */
record PlacementBody(String boxId, String location) {

    Placement toDomain() {
        BoxId box = boxId == null || boxId.isBlank() ? null : new BoxId(boxId);
        return new Placement(box, location);
    }

    static PlacementBody from(Placement placement) {
        BoxId box = placement.boxId();
        return new PlacementBody(box == null ? null : box.value(), placement.location());
    }
}
