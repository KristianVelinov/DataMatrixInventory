package com.inventory.scanner.sticker;

import java.util.List;

/**
 * Result of making the roll match a set of IDs.
 *
 * @param total             stickers in the roll afterwards
 * @param added             IDs that had no readable sticker
 * @param removed           IDs whose stickers were no longer wanted
 * @param unreadableRemoved damaged or malformed entries that were dropped
 * @param duplicatesRemoved extra copies that were dropped
 */
public record SyncReport(
        int total,
        List<String> added,
        List<String> removed,
        int unreadableRemoved,
        int duplicatesRemoved) {
}
