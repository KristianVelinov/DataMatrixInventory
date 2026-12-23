package com.inventory.client.model;

/** Filters of an item list; {@code null} or blank means no filter. */
public record ItemQuery(
        String text, String category, String manufacturer, String boxId, Archive archive, int page, int size) {
}
