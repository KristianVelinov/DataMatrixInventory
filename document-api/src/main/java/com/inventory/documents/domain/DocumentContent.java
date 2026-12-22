package com.inventory.documents.domain;

/** Where the content of a document is. */
public sealed interface DocumentContent permits StoredFile, ExternalLink {
}
