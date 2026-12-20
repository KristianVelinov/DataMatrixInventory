package com.inventory.api.item.application;

import com.inventory.api.box.BoxDirectory;
import com.inventory.api.box.BoxId;
import com.inventory.api.box.UnknownBoxException;
import com.inventory.api.item.domain.Item;
import com.inventory.api.item.domain.ItemDetails;
import com.inventory.api.item.domain.ItemId;
import com.inventory.api.item.domain.ItemNotFoundException;
import com.inventory.api.item.domain.ItemVersionConflictException;
import com.inventory.api.item.domain.Placement;
import com.inventory.api.label.LabelNotifier;
import com.inventory.common.auth.GroupId;
import com.inventory.common.tx.Transactions;
import java.time.Clock;
import java.time.LocalDate;
import java.util.function.UnaryOperator;

public final class ItemCommandService implements ItemManagement {

    private final Transactions transactions;
    private final ItemRepository items;
    private final ItemIdGenerator ids;
    private final BoxDirectory boxes;
    private final Clock clock;
    private final LabelNotifier labels;

    public ItemCommandService(
            Transactions transactions,
            ItemRepository items,
            ItemIdGenerator ids,
            BoxDirectory boxes,
            Clock clock,
            LabelNotifier labels) {
        this.transactions = transactions;
        this.items = items;
        this.ids = ids;
        this.boxes = boxes;
        this.clock = clock;
        this.labels = labels;
    }

    @Override
    public Item create(GroupId group, ItemDetails details) {
        Item created = transactions.write(() -> {
            requireNoFuturePurchase(details);
            requireExistingBox(group, details.placement());
            return items.insert(group, ids.nextId(), details);
        });
        // Only after the commit: a label must never exist for an item that was rolled back.
        labels.created(created.id().value());
        return created;
    }

    @Override
    public Item update(GroupId group, ItemId id, long expectedVersion, ItemDetails details) {
        return change(group, id, current -> {
            if (current.version() != expectedVersion) {
                throw new ItemVersionConflictException(id);
            }
            requireNoFuturePurchase(details);
            requireExistingBox(group, details.placement());
            return current.withDetails(details);
        });
    }

    @Override
    public Item move(GroupId group, ItemId id, Placement placement) {
        return change(group, id, current -> {
            requireExistingBox(group, placement);
            return current.movedTo(placement);
        });
    }

    @Override
    public Item archive(GroupId group, ItemId id) {
        return change(group, id, current -> current.archived(clock.instant()));
    }

    @Override
    public Item restore(GroupId group, ItemId id) {
        return change(group, id, Item::restored);
    }

    @Override
    public void delete(GroupId group, ItemId id) {
        transactions.write(() -> {
            if (!items.delete(group, id)) {
                throw new ItemNotFoundException(id);
            }
            return null;
        });
        // After the commit, so a label is never removed from an item that still exists.
        labels.removed(id.value());
    }

    /** Load, modify and save in one transaction; an unchanged item is not written. */
    private Item change(GroupId group, ItemId id, UnaryOperator<Item> modification) {
        return transactions.write(() -> {
            Item current = items.findById(group, id).orElseThrow(() -> new ItemNotFoundException(id));
            Item changed = modification.apply(current);
            return changed.equals(current) ? current : items.update(group, changed);
        });
    }

    /** "Today" is the date in the clock's time zone. */
    private void requireNoFuturePurchase(ItemDetails details) {
        details.purchase().requireNotAfter(LocalDate.now(clock));
    }

    private void requireExistingBox(GroupId group, Placement placement) {
        BoxId boxId = placement.boxId();
        if (boxId != null && !boxes.exists(group, boxId)) {
            throw new UnknownBoxException(boxId);
        }
    }
}
