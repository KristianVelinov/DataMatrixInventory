package com.inventory.documents.domain;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

public final class UnknownItemException extends DomainException {

    private static final long serialVersionUID = 1L;

    public UnknownItemException(ItemId id) {
        super(ErrorType.UNPROCESSABLE, "Item " + id + " does not exist");
    }
}
