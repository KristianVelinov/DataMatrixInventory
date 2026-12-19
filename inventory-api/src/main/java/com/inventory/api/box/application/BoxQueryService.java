package com.inventory.api.box.application;

import com.inventory.api.box.BoxId;
import com.inventory.api.box.domain.BoxNotFoundException;
import com.inventory.common.auth.GroupId;
import com.inventory.common.paging.PageQuery;
import com.inventory.common.paging.PageResult;
import com.inventory.common.tx.Transactions;
import com.inventory.common.validation.Texts;

public final class BoxQueryService implements BoxCatalog {

    private final Transactions transactions;
    private final BoxQueries queries;

    public BoxQueryService(Transactions transactions, BoxQueries queries) {
        this.transactions = transactions;
        this.queries = queries;
    }

    @Override
    public BoxOverview get(GroupId group, BoxId id) {
        return transactions.read(
                () -> queries.find(group, id).orElseThrow(() -> new BoxNotFoundException(id)));
    }

    @Override
    public PageResult<BoxOverview> search(GroupId group, String text, PageQuery page) {
        String cleaned = Texts.optional(text, "q", 200);
        return transactions.read(() -> queries.search(group, cleaned, page));
    }
}
