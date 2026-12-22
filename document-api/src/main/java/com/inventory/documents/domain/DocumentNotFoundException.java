package com.inventory.documents.domain;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

public final class DocumentNotFoundException extends DomainException {

    private static final long serialVersionUID = 1L;

    public DocumentNotFoundException(DocumentId id) {
        super(ErrorType.NOT_FOUND, "Document " + id + " does not exist");
    }
}
