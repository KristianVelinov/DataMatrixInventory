package com.inventory.documents.persistence;

import com.inventory.common.paging.PageQuery;
import com.inventory.common.paging.PageResult;
import com.inventory.db.Database;
import com.inventory.db.Like;
import com.inventory.documents.application.DocumentSearch;
import com.inventory.documents.application.DocumentSearchCriteria;
import com.inventory.documents.domain.Document;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class JdbcDocumentSearch implements DocumentSearch {

    private final Database database;

    public JdbcDocumentSearch(Database database) {
        this.database = database;
    }

    @Override
    public PageResult<Document> search(DocumentSearchCriteria criteria, PageQuery page) {
        List<String> conditions = new ArrayList<>();
        Map<String, Object> filters = new LinkedHashMap<>();
        conditions.add("group_id = :group");
        filters.put("group", criteria.group().value());
        if (criteria.itemId() != null) {
            conditions.add("EXISTS (SELECT 1 FROM item_documents f"
                    + " WHERE f.document_id = documents.id AND f.item_id = :item)");
            filters.put("item", criteria.itemId().value());
        }
        if (criteria.type() != null) {
            conditions.add("type = :type");
            filters.put("type", criteria.type().name());
        }
        List<String> terms = criteria.terms();
        for (int n = 0; n < terms.size(); n++) {
            conditions.add("concat_ws(' ', title, file_name, url) ILIKE :term" + n);
            filters.put("term" + n, Like.contains(terms.get(n)));
        }
        String where = " WHERE " + String.join(" AND ", conditions);

        long total = database.sql("SELECT count(*) FROM documents" + where)
                .params(filters)
                .single(row -> row.getLong(1));
        // The item IDs are collected only for the documents of this page.
        List<Document> found = total <= page.offset()
                ? List.of()
                : database.sql("SELECT " + DocumentRows.COLUMNS + " FROM (SELECT * FROM documents" + where
                                + " ORDER BY created_at DESC, id LIMIT :limit OFFSET :offset) d"
                                + " ORDER BY d.created_at DESC, d.id")
                        .params(filters)
                        .param("limit", page.size())
                        .param("offset", page.offset())
                        .list(DocumentRows.DOCUMENT);
        return new PageResult<>(found, page.page(), page.size(), total);
    }
}
