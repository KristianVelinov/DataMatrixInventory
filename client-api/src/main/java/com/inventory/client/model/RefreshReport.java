package com.inventory.client.model;

import java.util.List;

/** What refreshing the sticker file changed. */
public record RefreshReport(
        int total,
        List<String> added,
        List<String> removed,
        int unreadableRemoved,
        int duplicatesRemoved) {
}
