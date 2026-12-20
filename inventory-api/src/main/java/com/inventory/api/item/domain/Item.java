package com.inventory.api.item.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * A stored item. Immutable: each change returns a new instance for the repository to save.
 *
 * @param version number of saved changes, used to detect concurrent edits
 */
public record Item(
        ItemId id,
        ItemDetails details,
        Instant archivedAt,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    public Item {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(details, "details");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
    }

    public boolean isArchived() {
        return archivedAt != null;
    }

    public Item withDetails(ItemDetails newDetails) {
        return new Item(id, newDetails, archivedAt, createdAt, updatedAt, version);
    }

    public Item movedTo(Placement placement) {
        return withDetails(details.withPlacement(placement));
    }

    /** Archiving again keeps the original time. */
    public Item archived(Instant when) {
        Objects.requireNonNull(when, "when");
        return isArchived() ? this : new Item(id, details, when, createdAt, updatedAt, version);
    }

    public Item restored() {
        return isArchived() ? new Item(id, details, null, createdAt, updatedAt, version) : this;
    }
}
