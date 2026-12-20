package com.inventory.api.item.persistence;

import com.inventory.api.item.application.ItemSearch;
import com.inventory.api.item.application.ItemSearchCriteria;
import com.inventory.api.item.application.ItemSummary;
import com.inventory.api.item.domain.ItemId;
import com.inventory.common.paging.PageQuery;
import com.inventory.common.paging.PageResult;
import com.inventory.db.Database;
import java.util.List;

public final class JdbcItemSearch implements ItemSearch {

    private final Database database;

    public JdbcItemSearch(Database database) {
        this.database = database;
    }

    @Override
    public PageResult<ItemSummary> search(ItemSearchCriteria criteria, PageQuery page) {
        ItemSearchSql sql = ItemSearchSql.of(criteria, page);
        long total = database.sql(sql.countSql())
                .params(sql.countParams())
                .single(row -> row.getLong(1));
        List<ItemSummary> items = total <= page.offset()
                ? List.of()
                : database.sql(sql.pageSql())
                        .params(sql.pageParams())
                        .list(row -> new ItemSummary(
                                new ItemId(row.getString("id")),
                                row.getString("title"),
                                row.getString("category"),
                                row.getString("manufacturer"),
                                row.getInt("quantity"),
                                row.getBigDecimal("price"),
                                ItemRows.boxId(row.getString("box_id")),
                                row.getString("box_name"),
                                row.getString("effective_location"),
                                row.getObject("archived_at") != null,
                                ItemRows.instant(row, "updated_at")));
        return new PageResult<>(items, page.page(), page.size(), total);
    }
}
