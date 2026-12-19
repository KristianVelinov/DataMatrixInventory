package com.inventory.api.box.persistence;

import com.inventory.api.box.BoxId;
import com.inventory.api.box.domain.Box;
import com.inventory.api.box.domain.BoxDetails;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;

final class BoxRows {

    static final String COLUMNS = "id, name, description, location, created_at, updated_at, version";

    private BoxRows() {
    }

    static Box box(ResultSet row) throws SQLException {
        return new Box(
                new BoxId(row.getString("id")),
                new BoxDetails(row.getString("name"), row.getString("description"), row.getString("location")),
                row.getObject("created_at", OffsetDateTime.class).toInstant(),
                row.getObject("updated_at", OffsetDateTime.class).toInstant(),
                row.getLong("version"));
    }
}
