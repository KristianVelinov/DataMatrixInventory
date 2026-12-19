package com.inventory.api.box.persistence;

import com.inventory.api.box.BoxId;
import com.inventory.api.box.application.BoxOverview;
import com.inventory.api.box.application.BoxQueries;
import com.inventory.common.auth.GroupId;
import com.inventory.common.paging.PageQuery;
import com.inventory.common.paging.PageResult;
import com.inventory.common.validation.Texts;
import com.inventory.db.Database;
import com.inventory.db.Like;
import com.inventory.db.RowMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class JdbcBoxQueries implements BoxQueries {

    private static final int MAX_TERMS = 10;

    private static final RowMapper<BoxOverview> OVERVIEW = row -> new BoxOverview(
            BoxRows.box(row), row.getLong("item_count"), row.getLong("archived_item_count"));

    private final Database database;

    public JdbcBoxQueries(Database database) {
        this.database = database;
    }

    @Override
    public Optional<BoxOverview> find(GroupId group, BoxId id) {
        return database.sql(withCounts("SELECT * FROM boxes WHERE id = :id AND group_id = :group"))
                .param("id", id.value())
                .param("group", group.value())
                .optional(OVERVIEW);
    }

    @Override
    public PageResult<BoxOverview> search(GroupId group, String text, PageQuery page) {
        List<String> conditions = new ArrayList<>();
        Map<String, Object> filters = new LinkedHashMap<>();
        conditions.add("group_id = :group");
        filters.put("group", group.value());
        List<String> terms = Texts.words(text, MAX_TERMS);
        for (int n = 0; n < terms.size(); n++) {
            conditions.add("concat_ws(' ', id, name, description, location) ILIKE :term" + n);
            filters.put("term" + n, Like.contains(terms.get(n)));
        }
        String where = " WHERE " + String.join(" AND ", conditions);

        long total = database.sql("SELECT count(*) FROM boxes" + where)
                .params(filters)
                .single(row -> row.getLong(1));
        List<BoxOverview> boxes = total <= page.offset()
                ? List.of()
                : database.sql(withCounts(
                                "SELECT * FROM boxes" + where + " ORDER BY name, id LIMIT :limit OFFSET :offset"))
                        .params(filters)
                        .param("limit", page.size())
                        .param("offset", page.offset())
                        .list(OVERVIEW);
        return new PageResult<>(boxes, page.page(), page.size(), total);
    }

    /** Counts items only for the selected boxes, using the index on {@code items.box_id}. */
    private static String withCounts(String selectedBoxes) {
        return """
                SELECT b.*, c.item_count, c.archived_item_count
                  FROM (%s) b
                 CROSS JOIN LATERAL (
                       SELECT count(*) FILTER (WHERE archived_at IS NULL)     AS item_count,
                              count(*) FILTER (WHERE archived_at IS NOT NULL) AS archived_item_count
                         FROM items
                        WHERE items.box_id = b.id) c
                 ORDER BY b.name, b.id""".formatted(selectedBoxes);
    }
}
