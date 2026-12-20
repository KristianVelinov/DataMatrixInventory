package com.inventory.api.item.application;

import com.inventory.api.item.domain.Item;
import com.inventory.api.item.domain.ItemId;
import com.inventory.common.auth.GroupId;
import com.inventory.common.paging.PageQuery;
import com.inventory.common.paging.PageResult;

/** Use cases that only read items. Another group's items do not exist. */
public interface ItemCatalog {

    Item get(GroupId group, ItemId id);

    PageResult<ItemSummary> search(ItemSearchCriteria criteria, PageQuery page);
}
