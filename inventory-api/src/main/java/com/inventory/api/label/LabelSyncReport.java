package com.inventory.api.label;

import java.util.List;

/** What a refresh changed. */
public record LabelSyncReport(
        int total,
        List<String> added,
        List<String> removed,
        int unreadableRemoved,
        int duplicatesRemoved) {
}
