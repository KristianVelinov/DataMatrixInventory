package com.inventory.api.box.application;

import com.inventory.api.box.BoxId;
import com.inventory.common.auth.GroupId;
import com.inventory.common.paging.PageQuery;
import com.inventory.common.paging.PageResult;
import java.util.Optional;

/** Read side of boxes, including item counts. */
public interface BoxQueries {

    Optional<BoxOverview> find(GroupId group, BoxId id);

    PageResult<BoxOverview> search(GroupId group, String text, PageQuery page);
}
