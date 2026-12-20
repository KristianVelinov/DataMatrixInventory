package com.inventory.api.item.persistence;

import com.inventory.api.item.application.ItemSearchCriteria;
import com.inventory.common.paging.PageQuery;
import com.inventory.db.Like;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the handwritten search statements. Only fixed SQL fragments are concatenated;
 * every user value is a bound parameter.
 */
record ItemSearchSql(
        String countSql,
        Map<String, Object> countParams,
        String pageSql,
        Map<String, Object> pageParams) {

    static ItemSearchSql of(ItemSearchCriteria criteria, PageQuery page) {
        List<String> conditions = new ArrayList<>();
        Map<String, Object> filters = new LinkedHashMap<>();
        conditions.add("i.group_id = :group");
        filters.put("group", criteria.group().value());

        switch (criteria.archive()) {
            case ACTIVE -> conditions.add("i.archived_at IS NULL");
            case ARCHIVED -> conditions.add("i.archived_at IS NOT NULL");
            case ALL -> { }
        }
        List<String> terms = criteria.terms();
        for (int n = 0; n < terms.size(); n++) {
            conditions.add("i.search_text ILIKE :term" + n);
            filters.put("term" + n, Like.contains(terms.get(n)));
        }
        if (criteria.category() != null) {
            conditions.add("lower(i.category) = lower(:category)");
            filters.put("category", criteria.category());
        }
        if (criteria.manufacturer() != null) {
            conditions.add("lower(i.manufacturer) = lower(:manufacturer)");
            filters.put("manufacturer", criteria.manufacturer());
        }
        if (criteria.boxId() != null) {
            conditions.add("i.box_id = :boxId");
            filters.put("boxId", criteria.boxId().value());
        }
        String where = " WHERE " + String.join(" AND ", conditions);

        Map<String, Object> pageParams = new LinkedHashMap<>(filters);
        pageParams.put("limit", page.size());
        pageParams.put("offset", page.offset());
        String order;
        if (terms.isEmpty()) {
            order = "i.updated_at DESC, i.id";
        } else {
            // Best title matches first.
            order = "word_similarity(:text, i.title) DESC, i.title, i.id";
            pageParams.put("text", criteria.text());
        }

        return new ItemSearchSql(
                "SELECT count(*) FROM items i" + where,
                filters,
                """
                SELECT i.id, i.title, i.category, i.manufacturer, i.quantity, i.price,
                       i.box_id, b.name AS box_name,
                       CASE WHEN i.box_id IS NULL THEN i.location ELSE b.location END AS effective_location,
                       i.archived_at, i.updated_at
                  FROM items i
                  LEFT JOIN boxes b ON b.id = i.box_id"""
                        + where
                        + " ORDER BY " + order
                        + " LIMIT :limit OFFSET :offset",
                pageParams);
    }
}
