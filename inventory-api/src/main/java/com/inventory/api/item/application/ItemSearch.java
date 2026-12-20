package com.inventory.api.item.application;

import com.inventory.common.paging.PageQuery;
import com.inventory.common.paging.PageResult;

/** Read side for lists, kept apart from {@link ItemRepository} so it can be optimised freely. */
public interface ItemSearch {
    PageResult<ItemSummary> search(ItemSearchCriteria criteria, PageQuery page);
}
