package com.inventory.documents.application;

import com.inventory.common.auth.Credentials;
import com.inventory.documents.domain.ItemId;

/** What the document service needs to know about items, which another service owns. */
public interface ItemDirectory {

    /**
     * Whether the caller's group has this item.
     *
     * @throws com.inventory.common.client.ServiceUnavailableException if it cannot be asked
     */
    boolean exists(Credentials caller, ItemId id);
}
