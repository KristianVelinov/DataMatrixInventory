package com.inventory.api.item.application;

import com.inventory.api.item.domain.Item;
import com.inventory.api.item.domain.ItemDetails;
import com.inventory.api.item.domain.ItemId;
import com.inventory.api.item.domain.ItemVersionConflictException;
import com.inventory.common.auth.GroupId;
import java.util.Optional;

/** Storage of single items. An ORM-based implementation could replace the JDBC one. */
public interface ItemRepository {

    Optional<Item> findById(GroupId group, ItemId id);

    Item insert(GroupId group, ItemId id, ItemDetails details);

    /**
     * Saves the item and returns it with its new version and timestamps.
     *
     * @throws ItemVersionConflictException if the stored version differs from {@code item.version()}
     */
    Item update(GroupId group, Item item);

    /** Returns whether there was such an item to delete. */
    boolean delete(GroupId group, ItemId id);
}
