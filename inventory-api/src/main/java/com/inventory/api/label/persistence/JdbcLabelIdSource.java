package com.inventory.api.label.persistence;

import com.inventory.api.label.LabelIdSource;
import com.inventory.common.auth.GroupId;
import com.inventory.db.Database;
import java.util.List;

public final class JdbcLabelIdSource implements LabelIdSource {

    private final Database database;

    public JdbcLabelIdSource(Database database) {
        this.database = database;
    }

    @Override
    public List<String> allIds() {
        // One statement, so items and boxes come from the same snapshot.
        return database.sql("SELECT id FROM items UNION ALL SELECT id FROM boxes ORDER BY id")
                .list(row -> row.getString(1));
    }

    @Override
    public List<String> idsOf(GroupId group) {
        return database.sql("""
                SELECT id FROM items WHERE group_id = :group
                 UNION ALL
                SELECT id FROM boxes WHERE group_id = :group
                 ORDER BY id""")
                .param("group", group.value())
                .list(row -> row.getString(1));
    }
}
