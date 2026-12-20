package com.inventory.api.item.persistence;

import com.inventory.api.box.BoxId;
import com.inventory.api.item.domain.Item;
import com.inventory.api.item.domain.ItemDetails;
import com.inventory.api.item.domain.ItemId;
import com.inventory.api.item.domain.Placement;
import com.inventory.api.item.domain.Purchase;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/** Conversion from result rows to Java objects. */
final class ItemRows {

    private ItemRows() {
    }

    static Item item(ResultSet row) throws SQLException {
        ItemDetails details = new ItemDetails(
                row.getString("title"),
                row.getString("description"),
                row.getString("category"),
                row.getString("manufacturer"),
                row.getInt("quantity"),
                row.getString("notes"),
                new Purchase(
                        row.getObject("purchase_date", LocalDate.class),
                        row.getBigDecimal("price"),
                        row.getString("supplier"),
                        row.getString("purchase_url")),
                new Placement(boxId(row.getString("box_id")), row.getString("location")));
        return new Item(
                new ItemId(row.getString("id")),
                details,
                instant(row, "archived_at"),
                instant(row, "created_at"),
                instant(row, "updated_at"),
                row.getLong("version"));
    }

    static BoxId boxId(String value) {
        return value == null ? null : new BoxId(value);
    }

    static Instant instant(ResultSet row, String column) throws SQLException {
        OffsetDateTime value = row.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
