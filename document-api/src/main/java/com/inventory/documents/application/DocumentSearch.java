package com.inventory.documents.application;

import com.inventory.common.paging.PageQuery;
import com.inventory.common.paging.PageResult;
import com.inventory.documents.domain.Document;

/** Read side for lists, newest first. */
public interface DocumentSearch {

    PageResult<Document> search(DocumentSearchCriteria criteria, PageQuery page);
}
