package com.inventory.api.box.application;

import com.inventory.api.box.BoxId;
import com.inventory.api.box.domain.Box;
import com.inventory.api.box.domain.BoxDetails;
import com.inventory.api.box.domain.BoxNotEmptyException;
import com.inventory.api.box.domain.BoxNotFoundException;
import com.inventory.api.box.domain.BoxVersionConflictException;
import com.inventory.api.label.LabelNotifier;
import com.inventory.common.auth.GroupId;
import com.inventory.common.tx.Transactions;
import java.util.function.UnaryOperator;

public final class BoxCommandService implements BoxManagement {

    private final Transactions transactions;
    private final BoxRepository boxes;
    private final BoxQueries queries;
    private final BoxIdGenerator ids;
    private final LabelNotifier labels;

    public BoxCommandService(
            Transactions transactions,
            BoxRepository boxes,
            BoxQueries queries,
            BoxIdGenerator ids,
            LabelNotifier labels) {
        this.transactions = transactions;
        this.boxes = boxes;
        this.queries = queries;
        this.ids = ids;
        this.labels = labels;
    }

    @Override
    public BoxOverview create(GroupId group, BoxDetails details) {
        Box created = transactions.write(() -> boxes.insert(group, ids.nextId(), details));
        labels.created(created.id().value());
        return new BoxOverview(created, 0, 0);
    }

    @Override
    public BoxOverview update(GroupId group, BoxId id, long expectedVersion, BoxDetails details) {
        return change(group, id, current -> {
            if (current.version() != expectedVersion) {
                throw new BoxVersionConflictException(id);
            }
            return current.withDetails(details);
        });
    }

    @Override
    public BoxOverview move(GroupId group, BoxId id, String location) {
        return change(group, id, current -> current.movedTo(location));
    }

    @Override
    public void delete(GroupId group, BoxId id) {
        transactions.write(() -> {
            BoxOverview overview = require(group, id);
            if (!overview.isEmpty()) {
                throw new BoxNotEmptyException(id, overview.itemCount(), overview.archivedItemCount());
            }
            // An item moved in right now is caught by the foreign key.
            boxes.delete(group, id);
            return null;
        });
        labels.removed(id.value());
    }

    /** Load, modify and save in one transaction; an unchanged box is not written. */
    private BoxOverview change(GroupId group, BoxId id, UnaryOperator<Box> modification) {
        return transactions.write(() -> {
            Box current = boxes.findById(group, id).orElseThrow(() -> new BoxNotFoundException(id));
            Box changed = modification.apply(current);
            if (!changed.equals(current)) {
                boxes.update(group, changed);
            }
            return require(group, id);
        });
    }

    private BoxOverview require(GroupId group, BoxId id) {
        return queries.find(group, id).orElseThrow(() -> new BoxNotFoundException(id));
    }
}
