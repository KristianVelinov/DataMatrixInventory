package com.inventory.api.item.http;

import com.inventory.api.box.BoxId;
import com.inventory.api.item.application.ItemSummary;
import com.inventory.common.paging.PageResult;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** One page of the item list. */
record ItemListResponse(List<Row> items, int page, int size, long totalItems, long totalPages) {

    record Row(
            String id,
            String title,
            String category,
            String manufacturer,
            int quantity,
            BigDecimal price,
            String boxId,
            String boxName,
            String location,
            boolean archived,
            Instant updatedAt) {

        static Row from(ItemSummary item) {
            BoxId box = item.boxId();
            return new Row(
                    item.id().value(),
                    item.title(),
                    item.category(),
                    item.manufacturer(),
                    item.quantity(),
                    item.price(),
                    box == null ? null : box.value(),
                    item.boxName(),
                    item.location(),
                    item.archived(),
                    item.updatedAt());
        }
    }

    static ItemListResponse from(PageResult<ItemSummary> result) {
        PageResult<Row> rows = result.map(Row::from);
        return new ItemListResponse(rows.items(), rows.page(), rows.size(), rows.totalItems(), rows.totalPages());
    }
}
