package com.inventory.api.box.application;

import com.inventory.api.box.domain.Box;

/** A box together with how much is in it. */
public record BoxOverview(Box box, long itemCount, long archivedItemCount) {

    public boolean isEmpty() {
        return itemCount == 0 && archivedItemCount == 0;
    }
}
