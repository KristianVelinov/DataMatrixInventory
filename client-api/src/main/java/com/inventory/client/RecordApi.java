package com.inventory.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.inventory.client.model.FoundRecord;

/** Looking up an item or box by its ID alone. */
public final class RecordApi {

    private final Transport inventory;

    RecordApi(Transport inventory) {
        this.inventory = inventory;
    }

    public FoundRecord find(String id) {
        return Records.from(inventory.get("/api/v1/records/" + Query.segment(id), JsonNode.class));
    }
}
