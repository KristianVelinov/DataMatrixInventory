package com.inventory.api;

import com.inventory.api.box.BoxDirectory;
import com.inventory.api.box.application.BoxCommandService;
import com.inventory.api.box.application.BoxQueries;
import com.inventory.api.box.application.BoxQueryService;
import com.inventory.api.box.http.BoxController;
import com.inventory.api.box.http.BoxRecordResolver;
import com.inventory.api.box.persistence.JdbcBoxDirectory;
import com.inventory.api.box.persistence.JdbcBoxQueries;
import com.inventory.api.box.persistence.JdbcBoxRepository;
import com.inventory.api.box.persistence.SequenceBoxIdGenerator;
import com.inventory.api.item.application.ItemCommandService;
import com.inventory.api.item.application.ItemQueryService;
import com.inventory.api.item.application.ItemRepository;
import com.inventory.api.item.http.BoxContentsController;
import com.inventory.api.item.http.ItemController;
import com.inventory.api.item.http.ItemRecordResolver;
import com.inventory.api.item.persistence.JdbcItemRepository;
import com.inventory.api.item.persistence.JdbcItemSearch;
import com.inventory.api.item.persistence.SequenceItemIdGenerator;
import com.inventory.api.label.LabelService;
import com.inventory.api.label.LabelStore;
import com.inventory.api.label.http.LabelController;
import com.inventory.api.label.persistence.JdbcLabelIdSource;
import com.inventory.api.record.RecordController;
import com.inventory.common.http.HttpModule;
import com.inventory.common.http.Router;
import com.inventory.db.Database;
import com.inventory.db.Migrations;
import java.time.Clock;
import java.util.List;

/**
 * Composition root of the inventory feature: the only place that chooses implementations.
 * A modular monolith can later host this next to other modules in one process.
 */
public final class InventoryModule implements HttpModule {

    public static final Migrations MIGRATIONS = new Migrations(
            "inventory",
            "db/migration/inventory",
            List.of(
                    "V001__boxes.sql",
                    "V002__items.sql",
                    "V003__purchase_date_range.sql",
                    "V004__box_versions.sql",
                    "V005__group_ownership.sql"));

    private final List<HttpModule> controllers;

    public InventoryModule(Database database, Clock clock, LabelStore labelStore) {
        LabelService labels = new LabelService(labelStore, new JdbcLabelIdSource(database));

        BoxDirectory boxDirectory = new JdbcBoxDirectory(database);
        BoxQueries boxQueries = new JdbcBoxQueries(database);
        BoxQueryService boxCatalog = new BoxQueryService(database, boxQueries);
        BoxCommandService boxManagement = new BoxCommandService(
                database, new JdbcBoxRepository(database), boxQueries, new SequenceBoxIdGenerator(database), labels);

        ItemRepository itemRepository = new JdbcItemRepository(database);
        ItemQueryService itemCatalog = new ItemQueryService(database, itemRepository, new JdbcItemSearch(database));
        ItemCommandService itemManagement = new ItemCommandService(database, itemRepository,
                new SequenceItemIdGenerator(database), boxDirectory, clock, labels);

        this.controllers = List.of(
                new ItemController(itemManagement, itemCatalog),
                new BoxController(boxManagement, boxCatalog),
                new BoxContentsController(itemCatalog, boxDirectory),
                new RecordController(List.of(
                        new ItemRecordResolver(itemCatalog),
                        new BoxRecordResolver(boxCatalog))),
                new LabelController(labels));
    }

    @Override
    public void register(Router router) {
        controllers.forEach(controller -> controller.register(router));
    }
}
