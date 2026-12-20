package com.inventory.api.item.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.inventory.api.item.application.ArchiveFilter;
import com.inventory.api.item.application.ItemSearchCriteria;
import com.inventory.common.auth.GroupId;
import com.inventory.common.paging.PageQuery;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ItemSearchSqlTest {

    private static final GroupId GROUP = new GroupId(new UUID(0, 1));

    @Test
    void userInputIsOnlyEverBound() {
        ItemSearchSql sql = ItemSearchSql.of(
                new ItemSearchCriteria(GROUP, "x'; DROP TABLE items;--", "c'at", null, null, null),
                new PageQuery(0, 10));

        assertFalse(sql.pageSql().contains("DROP"));
        assertFalse(sql.countSql().contains("c'at"));
        assertEquals("c'at", sql.pageParams().get("category"));
    }

    @Test
    void pagingParametersStayOutOfTheCountStatement() {
        ItemSearchSql sql = ItemSearchSql.of(
                new ItemSearchCriteria(GROUP, null, null, null, null, ArchiveFilter.ALL),
                new PageQuery(3, 25));

        // Even a search without filters stays inside the group.
        assertEquals(Map.of("group", GROUP.value()), sql.countParams());
        assertEquals("SELECT count(*) FROM items i WHERE i.group_id = :group", sql.countSql());
        assertEquals(Map.of("group", GROUP.value(), "limit", 25, "offset", 75L), sql.pageParams());
        assertTrue(sql.pageSql().contains("ORDER BY i.updated_at DESC"));
    }
}
