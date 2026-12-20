package com.inventory.api.item.domain;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

/** Someone else saved the item in the meantime. */
public final class ItemVersionConflictException extends DomainException {

    private static final long serialVersionUID = 1L;

    public ItemVersionConflictException(ItemId id) {
        super(ErrorType.CONFLICT, "Item " + id + " was changed by someone else; reload it and try again");
    }
}
