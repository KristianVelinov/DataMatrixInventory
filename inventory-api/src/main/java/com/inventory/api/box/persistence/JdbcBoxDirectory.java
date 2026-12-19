package com.inventory.api.box.persistence;

import com.inventory.api.box.BoxDirectory;
import com.inventory.api.box.BoxId;
import com.inventory.common.auth.GroupId;
import com.inventory.db.Database;

public final class JdbcBoxDirectory implements BoxDirectory {

    private final Database database;

    public JdbcBoxDirectory(Database database) {
        this.database = database;
    }

    @Override
    public boolean exists(GroupId group, BoxId id) {
        return database.sql("SELECT EXISTS (SELECT 1 FROM boxes WHERE id = :id AND group_id = :group)")
                .param("id", id.value())
                .param("group", group.value())
                .single(row -> row.getBoolean(1));
    }
}
