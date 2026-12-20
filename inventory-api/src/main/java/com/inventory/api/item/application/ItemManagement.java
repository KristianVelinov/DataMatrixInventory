package com.inventory.api.item.application;

import com.inventory.api.item.domain.Item;
import com.inventory.api.item.domain.ItemDetails;
import com.inventory.api.item.domain.ItemId;
import com.inventory.api.item.domain.Placement;
import com.inventory.common.auth.GroupId;

/** Use cases that change the items of a group. Another group's items do not exist. */
public interface ItemManagement {

    Item create(GroupId group, ItemDetails details);

    /** Replaces all editable fields, provided the item is still at {@code expectedVersion}. */
    Item update(GroupId group, ItemId id, long expectedVersion, ItemDetails details);

    Item move(GroupId group, ItemId id, Placement placement);

    Item archive(GroupId group, ItemId id);

    Item restore(GroupId group, ItemId id);

    /**
     * Removes the item for good, archived or not, with its label. Its ID is never used again.
     * Documents attached to it are kept.
     */
    void delete(GroupId group, ItemId id);
}
