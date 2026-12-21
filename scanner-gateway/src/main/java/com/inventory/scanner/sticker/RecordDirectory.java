package com.inventory.scanner.sticker;

import com.inventory.common.auth.Credentials;
import java.util.Set;

/** Which records are the caller's. Only the inventory knows. */
public interface RecordDirectory {

    /**
     * The IDs of the items and boxes of the caller's group.
     *
     * @throws com.inventory.common.client.ServiceUnavailableException if it cannot be asked
     */
    Set<String> idsOf(Credentials caller);
}
