package com.inventory.api.item.application;

import com.inventory.api.box.BoxId;
import com.inventory.common.auth.GroupId;
import com.inventory.common.validation.Texts;
import java.util.List;
import java.util.Objects;

/**
 * Which items of a group to list; a {@code null} filter does not filter.
 *
 * @param group always applies
 * @param text words that must all appear somewhere in the item's text fields or ID
 */
public record ItemSearchCriteria(
        GroupId group,
        String text,
        String category,
        String manufacturer,
        BoxId boxId,
        ArchiveFilter archive) {

    private static final int MAX_TERMS = 10;

    public ItemSearchCriteria {
        Objects.requireNonNull(group, "group");
        text = Texts.optional(text, "q", 200);
        category = Texts.optional(category, "category", 100);
        manufacturer = Texts.optional(manufacturer, "manufacturer", 150);
        archive = archive == null ? ArchiveFilter.ACTIVE : archive;
    }

    /** The distinct words of the search text, at most {@value #MAX_TERMS}. */
    public List<String> terms() {
        return Texts.words(text, MAX_TERMS);
    }
}
