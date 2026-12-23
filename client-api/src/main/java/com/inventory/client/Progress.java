package com.inventory.client;

/** Told how far a transfer has got. Called on a background thread. */
@FunctionalInterface
public interface Progress {

    Progress NONE = (done, total) -> { };

    /** @param total the number of bytes expected, or -1 if unknown */
    void update(long done, long total);
}
