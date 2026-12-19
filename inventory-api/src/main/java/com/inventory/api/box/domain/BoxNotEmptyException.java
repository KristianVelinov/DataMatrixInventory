package com.inventory.api.box.domain;

import com.inventory.api.box.BoxId;
import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

/** Deleting a box never deletes or silently relocates what is in it. */
public final class BoxNotEmptyException extends DomainException {

    private static final long serialVersionUID = 1L;

    public BoxNotEmptyException(BoxId id, long items, long archivedItems) {
        super(ErrorType.CONFLICT, "Box " + id + " still holds " + (items + archivedItems) + " item(s), "
                + archivedItems + " of them archived; move them out first");
    }
}
