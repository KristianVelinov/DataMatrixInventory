package com.inventory.api.item.persistence;

import com.inventory.api.item.application.ItemIdGenerator;
import com.inventory.api.item.domain.ItemId;
import com.inventory.db.Database;

/** Uses the PostgreSQL sequence, which also backs the column default. */
public final class SequenceItemIdGenerator implements ItemIdGenerator {

    private final Database database;

    public SequenceItemIdGenerator(Database database) {
        this.database = database;
    }

    @Override
    public ItemId nextId() {
        return database.sql("SELECT next_item_id()").single(row -> new ItemId(row.getString(1)));
    }
}
