package com.inventory.documents.application;

import com.inventory.common.auth.GroupId;
import com.inventory.common.validation.Texts;
import com.inventory.documents.domain.DocumentType;
import com.inventory.documents.domain.ItemId;
import java.util.List;
import java.util.Objects;

/**
 * Which documents of a group to list; a {@code null} filter does not restrict.
 *
 * @param group always applies
 * @param text words that must all appear in the title, file name or URL
 */
public record DocumentSearchCriteria(GroupId group, ItemId itemId, DocumentType type, String text) {

    private static final int MAX_TERMS = 10;

    public DocumentSearchCriteria {
        Objects.requireNonNull(group, "group");
        text = Texts.optional(text, "q", 200);
    }

    public List<String> terms() {
        return Texts.words(text, MAX_TERMS);
    }
}
