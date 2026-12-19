package com.inventory.api.box.persistence;

import com.inventory.api.box.BoxId;
import com.inventory.api.box.application.BoxIdGenerator;
import com.inventory.db.Database;

/** Uses the PostgreSQL sequence, which also backs the column default. */
public final class SequenceBoxIdGenerator implements BoxIdGenerator {

    private final Database database;

    public SequenceBoxIdGenerator(Database database) {
        this.database = database;
    }

    @Override
    public BoxId nextId() {
        return database.sql("SELECT next_box_id()").single(row -> new BoxId(row.getString(1)));
    }
}
