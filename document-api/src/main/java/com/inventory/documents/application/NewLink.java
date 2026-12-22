package com.inventory.documents.application;

import com.inventory.common.validation.Texts;
import com.inventory.documents.domain.Document;
import com.inventory.documents.domain.DocumentType;
import com.inventory.documents.domain.ExternalLink;
import com.inventory.documents.domain.ItemId;
import java.util.List;
import java.util.Objects;

public record NewLink(ExternalLink link, DocumentType type, String title, List<ItemId> itemIds) {

    public NewLink {
        Objects.requireNonNull(link, "link");
        Objects.requireNonNull(type, "type");
        title = Texts.required(title, "title", Document.MAX_TITLE_LENGTH);
        itemIds = itemIds.stream().distinct().toList();
    }
}
