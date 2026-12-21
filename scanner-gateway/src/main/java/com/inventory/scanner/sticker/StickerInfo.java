package com.inventory.scanner.sticker;

/**
 * What one sticker in the roll says.
 *
 * @param position 1-based position in the file
 * @param id       the decoded ID, or {@code null} if unreadable
 * @param problem  why it is unreadable, or {@code null}
 */
public record StickerInfo(int position, String id, int correctedCodewords, String problem) {
}
