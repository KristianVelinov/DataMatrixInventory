package com.inventory.api.box.application;

import com.inventory.api.box.BoxId;

/** Hands out IDs that have never been used. Must be safe under concurrency. */
public interface BoxIdGenerator {
    BoxId nextId();
}
