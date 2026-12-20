package com.inventory.api.item.domain;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

public final class ItemNotFoundException extends DomainException {

    private static final long serialVersionUID = 1L;

    public ItemNotFoundException(ItemId id) {
        super(ErrorType.NOT_FOUND, "Item " + id + " does not exist");
    }
}
