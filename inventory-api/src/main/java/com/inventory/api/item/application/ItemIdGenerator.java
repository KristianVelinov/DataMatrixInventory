package com.inventory.api.item.application;

import com.inventory.api.item.domain.ItemId;

/** Hands out IDs that have never been used. Must be safe under concurrency. */
public interface ItemIdGenerator {
    ItemId nextId();
}
