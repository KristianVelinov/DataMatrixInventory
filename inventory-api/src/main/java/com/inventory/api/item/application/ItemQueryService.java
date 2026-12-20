package com.inventory.api.item.application;

import com.inventory.api.item.domain.Item;
import com.inventory.api.item.domain.ItemId;
import com.inventory.api.item.domain.ItemNotFoundException;
import com.inventory.common.auth.GroupId;
import com.inventory.common.paging.PageQuery;
import com.inventory.common.paging.PageResult;
import com.inventory.common.tx.Transactions;

public final class ItemQueryService implements ItemCatalog {

    private final Transactions transactions;
    private final ItemRepository items;
    private final ItemSearch itemSearch;

    public ItemQueryService(Transactions transactions, ItemRepository items, ItemSearch itemSearch) {
        this.transactions = transactions;
        this.items = items;
        this.itemSearch = itemSearch;
    }

    @Override
    public Item get(GroupId group, ItemId id) {
        return transactions.read(
                () -> items.findById(group, id).orElseThrow(() -> new ItemNotFoundException(id)));
    }

    @Override
    public PageResult<ItemSummary> search(ItemSearchCriteria criteria, PageQuery page) {
        // One snapshot, so the total and the page agree with each other.
        return transactions.read(() -> itemSearch.search(criteria, page));
    }
}
