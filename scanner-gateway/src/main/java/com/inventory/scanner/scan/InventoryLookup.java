package com.inventory.scanner.scan;

import com.inventory.common.auth.Credentials;
import java.util.Optional;

/** Passes a scanned ID to the inventory. The gateway does not interpret the record. */
public interface InventoryLookup {

    /**
     * The record behind an ID, or empty if the caller's group has none.
     *
     * @throws com.inventory.common.client.ServiceUnavailableException if the inventory cannot answer
     */
    Optional<Object> find(Credentials caller, String id);
}
