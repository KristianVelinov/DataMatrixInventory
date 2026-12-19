package com.inventory.api.box.persistence;

import com.inventory.api.box.BoxId;
import com.inventory.api.box.application.BoxRepository;
import com.inventory.api.box.domain.Box;
import com.inventory.api.box.domain.BoxDetails;
import com.inventory.api.box.domain.BoxVersionConflictException;
import com.inventory.common.auth.GroupId;
import com.inventory.db.Database;
import java.util.Optional;

public final class JdbcBoxRepository implements BoxRepository {

    private final Database database;

    public JdbcBoxRepository(Database database) {
        this.database = database;
    }

    @Override
    public Optional<Box> findById(GroupId group, BoxId id) {
        return database.sql("SELECT " + BoxRows.COLUMNS + " FROM boxes WHERE id = :id AND group_id = :group")
                .param("id", id.value())
                .param("group", group.value())
                .optional(BoxRows::box);
    }

    @Override
    public Box insert(GroupId group, BoxId id, BoxDetails details) {
        return database.sql("""
                INSERT INTO boxes (id, group_id, name, description, location)
                VALUES (:id, :group, :name, :description, :location)
                RETURNING\s""" + BoxRows.COLUMNS)
                .param("id", id.value())
                .param("group", group.value())
                .param("name", details.name())
                .param("description", details.description())
                .param("location", details.location())
                .single(BoxRows::box);
    }

    @Override
    public Box update(GroupId group, Box box) {
        // updated_at is set by a database trigger.
        return database.sql("""
                UPDATE boxes
                   SET name = :name, description = :description, location = :location, version = version + 1
                 WHERE id = :id AND group_id = :group AND version = :version
                RETURNING\s""" + BoxRows.COLUMNS)
                .param("id", box.id().value())
                .param("group", group.value())
                .param("version", box.version())
                .param("name", box.details().name())
                .param("description", box.details().description())
                .param("location", box.details().location())
                .optional(BoxRows::box)
                .orElseThrow(() -> new BoxVersionConflictException(box.id()));
    }

    @Override
    public void delete(GroupId group, BoxId id) {
        database.sql("DELETE FROM boxes WHERE id = :id AND group_id = :group")
                .param("id", id.value())
                .param("group", group.value())
                .update();
    }
}
