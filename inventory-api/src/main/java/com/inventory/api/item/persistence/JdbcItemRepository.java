package com.inventory.api.item.persistence;

import com.inventory.api.box.BoxId;
import com.inventory.api.item.application.ItemRepository;
import com.inventory.api.item.domain.Item;
import com.inventory.api.item.domain.ItemDetails;
import com.inventory.api.item.domain.ItemId;
import com.inventory.api.item.domain.ItemVersionConflictException;
import com.inventory.common.auth.GroupId;
import com.inventory.db.Database;
import com.inventory.db.Query;
import java.util.Optional;

public final class JdbcItemRepository implements ItemRepository {

    private static final String COLUMNS = """
            id, title, description, category, manufacturer, quantity, notes,
            purchase_date, price, supplier, purchase_url, box_id, location,
            archived_at, created_at, updated_at, version""";

    private final Database database;

    public JdbcItemRepository(Database database) {
        this.database = database;
    }

    @Override
    public Optional<Item> findById(GroupId group, ItemId id) {
        return database.sql("SELECT " + COLUMNS + " FROM items WHERE id = :id AND group_id = :group")
                .param("id", id.value())
                .param("group", group.value())
                .optional(ItemRows::item);
    }

    @Override
    public Item insert(GroupId group, ItemId id, ItemDetails details) {
        Query insert = database.sql("""
                INSERT INTO items (id, group_id, title, description, category, manufacturer, quantity, notes,
                                   purchase_date, price, supplier, purchase_url, box_id, location)
                VALUES (:id, :group, :title, :description, :category, :manufacturer, :quantity, :notes,
                        :purchaseDate, :price, :supplier, :purchaseUrl, :boxId, :location)
                RETURNING\s""" + COLUMNS)
                .param("id", id.value())
                .param("group", group.value());
        return bind(insert, details).single(ItemRows::item);
    }

    @Override
    public Item update(GroupId group, Item item) {
        // updated_at is set by a database trigger.
        Query update = database.sql("""
                UPDATE items
                   SET title = :title, description = :description, category = :category,
                       manufacturer = :manufacturer, quantity = :quantity, notes = :notes,
                       purchase_date = :purchaseDate, price = :price, supplier = :supplier,
                       purchase_url = :purchaseUrl, box_id = :boxId, location = :location,
                       archived_at = :archivedAt, version = version + 1
                 WHERE id = :id AND group_id = :group AND version = :version
                RETURNING\s""" + COLUMNS)
                .param("id", item.id().value())
                .param("group", group.value())
                .param("version", item.version())
                .param("archivedAt", item.archivedAt());
        return bind(update, item.details())
                .optional(ItemRows::item)
                .orElseThrow(() -> new ItemVersionConflictException(item.id()));
    }

    @Override
    public boolean delete(GroupId group, ItemId id) {
        // The document service's links to the item go with it (ON DELETE CASCADE).
        return database.sql("DELETE FROM items WHERE id = :id AND group_id = :group")
                .param("id", id.value())
                .param("group", group.value())
                .update() > 0;
    }

    private static Query bind(Query query, ItemDetails details) {
        BoxId boxId = details.placement().boxId();
        return query
                .param("title", details.title())
                .param("description", details.description())
                .param("category", details.category())
                .param("manufacturer", details.manufacturer())
                .param("quantity", details.quantity())
                .param("notes", details.notes())
                .param("purchaseDate", details.purchase().date())
                .param("price", details.purchase().price())
                .param("supplier", details.purchase().supplier())
                .param("purchaseUrl", details.purchase().url())
                .param("boxId", boxId == null ? null : boxId.value())
                .param("location", details.placement().location());
    }
}
