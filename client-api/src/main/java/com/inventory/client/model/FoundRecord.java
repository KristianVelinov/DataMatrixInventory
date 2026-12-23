package com.inventory.client.model;

/**
 * What an ID refers to. Exactly one of {@code item} and {@code box} is set for the types this
 * client knows.
 *
 * @param type {@code item} or {@code box}
 */
public record FoundRecord(String id, String type, Item item, Box box) {
}
