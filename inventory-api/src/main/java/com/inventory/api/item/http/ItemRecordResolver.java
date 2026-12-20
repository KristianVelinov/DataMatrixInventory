package com.inventory.api.item.http;

import com.inventory.api.item.application.ItemCatalog;
import com.inventory.api.item.domain.ItemId;
import com.inventory.api.record.RecordResolver;
import com.inventory.common.auth.GroupId;

public final class ItemRecordResolver implements RecordResolver {

    private final ItemCatalog catalog;

    public ItemRecordResolver(ItemCatalog catalog) {
        this.catalog = catalog;
    }

    @Override
    public String type() {
        return "item";
    }

    @Override
    public boolean handles(String id) {
        return id.startsWith("A");
    }

    @Override
    public Object find(GroupId group, String id) {
        return ItemResponse.from(catalog.get(group, new ItemId(id)));
    }
}
