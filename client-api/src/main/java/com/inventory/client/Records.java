package com.inventory.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.inventory.client.model.Box;
import com.inventory.client.model.FoundRecord;
import com.inventory.client.model.Item;

/** Turns the inventory's "what is this ID" answer into typed objects. */
final class Records {

    private Records() {
    }

    static FoundRecord from(JsonNode answer) {
        if (answer == null || answer.isNull()) {
            return null;
        }
        String type = answer.path("type").asText();
        try {
            Item item = type.equals("item") ? Transport.JSON.treeToValue(answer.get("record"), Item.class) : null;
            Box box = type.equals("box") ? Transport.JSON.treeToValue(answer.get("record"), Box.class) : null;
            return new FoundRecord(answer.path("id").asText(), type, item, box);
        } catch (JsonProcessingException e) {
            throw new ApiException(200, "The record has a form this program cannot read", null, e);
        }
    }
}
