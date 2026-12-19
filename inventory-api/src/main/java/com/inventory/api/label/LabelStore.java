package com.inventory.api.label;

import java.util.List;

/**
 * The place where labels are kept, owned by another module.
 *
 * <p>All methods throw {@code ServiceUnavailableException} if it cannot be reached.
 */
public interface LabelStore {

    void add(String id);

    void remove(String id);

    /** Makes the store hold a label for exactly the given IDs. */
    LabelSyncReport synchronise(List<String> ids);
}
