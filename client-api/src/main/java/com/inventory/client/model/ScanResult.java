package com.inventory.client.model;

/**
 * @param position which sticker of the file was read, or {@code null} for raw data
 * @param record   set when {@code status} is {@link Status#FOUND}
 */
public record ScanResult(
        Integer position,
        String id,
        int correctedCodewords,
        int rotation,
        Status status,
        FoundRecord record) {

    public enum Status {
        FOUND,
        /** Readable, but the group has no such record. */
        UNKNOWN_ID,
        INVENTORY_UNAVAILABLE
    }
}
