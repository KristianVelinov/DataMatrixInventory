package com.inventory.documents.domain;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

public final class DocumentVersionConflictException extends DomainException {

    private static final long serialVersionUID = 1L;

    public DocumentVersionConflictException(DocumentId id) {
        super(ErrorType.CONFLICT, "Document " + id + " was changed by someone else; reload it and try again");
    }
}
