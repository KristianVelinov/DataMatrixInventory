package com.inventory.scanner.scan;

/**
 * @param position           which sticker was read, if the data came from the sticker file
 * @param id                 the decoded ID
 * @param correctedCodewords damage repaired by error correction
 * @param rotation           degrees the symbol had to be turned
 * @param record             what the inventory holds for the ID, when {@code status} is FOUND
 */
public record ScanResult(
        Integer position,
        String id,
        int correctedCodewords,
        int rotation,
        Status status,
        Object record) {

    public enum Status {
        /** The record is included. */
        FOUND,
        /** A readable ID that the caller's group does not have. */
        UNKNOWN_ID,
        /** Decoded, but the inventory could not be asked. */
        INVENTORY_UNAVAILABLE
    }
}
