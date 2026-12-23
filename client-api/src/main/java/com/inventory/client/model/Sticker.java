package com.inventory.client.model;

/**
 * @param position place in the sticker file, counting from 1
 * @param id       {@code null} if the sticker cannot be read
 * @param problem  why it cannot be read
 */
public record Sticker(int position, String id, int correctedCodewords, String problem) {
}
