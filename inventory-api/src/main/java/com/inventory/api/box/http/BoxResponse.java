package com.inventory.api.box.http;

import com.inventory.api.box.application.BoxOverview;
import com.inventory.api.box.domain.Box;
import java.time.Instant;

/**
 * Public JSON form of a box.
 *
 * @param itemCount items inside that are not archived
 */
record BoxResponse(
        String id,
        String name,
        String description,
        String location,
        long itemCount,
        long archivedItemCount,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    static BoxResponse from(BoxOverview overview) {
        Box box = overview.box();
        return new BoxResponse(
                box.id().value(),
                box.details().name(),
                box.details().description(),
                box.details().location(),
                overview.itemCount(),
                overview.archivedItemCount(),
                box.createdAt(),
                box.updatedAt(),
                box.version());
    }
}
