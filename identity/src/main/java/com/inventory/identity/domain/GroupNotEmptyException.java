package com.inventory.identity.domain;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

public final class GroupNotEmptyException extends DomainException {

    private static final long serialVersionUID = 1L;

    public GroupNotEmptyException() {
        super(ErrorType.CONFLICT, "The group still has items, boxes or documents, so it cannot be deleted");
    }
}
