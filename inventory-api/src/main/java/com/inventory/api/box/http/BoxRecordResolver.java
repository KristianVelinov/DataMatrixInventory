package com.inventory.api.box.http;

import com.inventory.api.box.BoxId;
import com.inventory.api.box.application.BoxCatalog;
import com.inventory.api.record.RecordResolver;
import com.inventory.common.auth.GroupId;

public final class BoxRecordResolver implements RecordResolver {

    private final BoxCatalog catalog;

    public BoxRecordResolver(BoxCatalog catalog) {
        this.catalog = catalog;
    }

    @Override
    public String type() {
        return "box";
    }

    @Override
    public boolean handles(String id) {
        return id.startsWith("B");
    }

    @Override
    public Object find(GroupId group, String id) {
        return BoxResponse.from(catalog.get(group, new BoxId(id)));
    }
}
