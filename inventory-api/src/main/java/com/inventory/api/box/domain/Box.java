package com.inventory.api.box.domain;

import com.inventory.api.box.BoxId;
import java.time.Instant;
import java.util.Objects;

/** A storage box. Its contents are the items that refer to it, not a list kept here. */
public record Box(BoxId id, BoxDetails details, Instant createdAt, Instant updatedAt, long version) {

    public Box {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(details, "details");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
    }

    public Box withDetails(BoxDetails newDetails) {
        return new Box(id, newDetails, createdAt, updatedAt, version);
    }

    public Box movedTo(String location) {
        return withDetails(details.withLocation(location));
    }
}
