package com.inventory.api.box.application;

import com.inventory.api.box.BoxId;
import com.inventory.common.auth.GroupId;
import com.inventory.common.paging.PageQuery;
import com.inventory.common.paging.PageResult;

/** Use cases that only read boxes. Another group's boxes do not exist. */
public interface BoxCatalog {

    BoxOverview get(GroupId group, BoxId id);

    /** @param text words that must all appear in the ID, name, description or location */
    PageResult<BoxOverview> search(GroupId group, String text, PageQuery page);
}
