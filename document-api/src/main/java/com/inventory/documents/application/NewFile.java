package com.inventory.documents.application;

import com.inventory.common.validation.Texts;
import com.inventory.documents.domain.Document;
import com.inventory.documents.domain.DocumentType;
import com.inventory.documents.domain.FileDescription;
import com.inventory.documents.domain.ItemId;
import java.util.List;
import java.util.Objects;

/**
 * Everything known about an upload before its content is read, so that mistakes are reported
 * before a large file is transferred into storage.
 *
 * @param title the file name when none is given
 */
public record NewFile(FileDescription file, DocumentType type, String title, List<ItemId> itemIds) {

    public NewFile {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(type, "type");
        String given = Texts.optional(title, "title", Document.MAX_TITLE_LENGTH);
        title = given != null ? given : Texts.required(file.fileName(), "title", Document.MAX_TITLE_LENGTH);
        itemIds = itemIds.stream().distinct().toList();
    }
}
