package com.inventory.api.item.http;

import com.inventory.api.item.application.ArchiveFilter;
import com.inventory.common.error.InvalidValueException;
import com.inventory.common.http.Request;
import com.inventory.common.paging.PageQuery;
import java.util.Locale;

/** Query parameters common to the item lists. */
final class ItemListParameters {

    private ItemListParameters() {
    }

    static PageQuery page(Request request) {
        return new PageQuery(
                request.queryInt("page", 0),
                request.queryInt("size", PageQuery.DEFAULT_SIZE));
    }

    static ArchiveFilter archive(Request request) {
        return request.query("archive").map(ItemListParameters::parse).orElse(ArchiveFilter.ACTIVE);
    }

    private static ArchiveFilter parse(String value) {
        try {
            return ArchiveFilter.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidValueException("archive", "must be active, archived or all");
        }
    }
}
