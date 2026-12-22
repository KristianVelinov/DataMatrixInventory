package com.inventory.documents.domain;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

public final class NotAFileException extends DomainException {

    private static final long serialVersionUID = 1L;

    public NotAFileException(DocumentId id, String url) {
        super(ErrorType.CONFLICT, "Document " + id + " has no stored file; it is a link to " + url);
    }
}
