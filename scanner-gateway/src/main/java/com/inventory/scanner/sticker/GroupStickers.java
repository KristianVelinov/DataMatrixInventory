package com.inventory.scanner.sticker;

import com.inventory.common.auth.Credentials;
import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;
import java.util.List;
import java.util.Set;

/**
 * The part of the shared sticker roll that one group may see and change: the stickers of its own
 * records. Unreadable stickers belong to nobody in particular and are shown to everyone.
 */
public final class GroupStickers {

    private final StickerService roll;
    private final RecordDirectory records;

    public GroupStickers(StickerService roll, RecordDirectory records) {
        this.roll = roll;
        this.records = records;
    }

    public List<StickerInfo> list(Credentials caller) {
        Set<String> own = records.idsOf(caller);
        return roll.list().stream()
                .filter(sticker -> sticker.id() == null || own.contains(sticker.id()))
                .toList();
    }

    /** Returns {@code true} if a sticker was added. */
    public boolean add(Credentials caller, String id) {
        requireOwn(caller, id);
        return roll.add(id);
    }

    /** Returns {@code true} if there was a sticker to remove. */
    public boolean remove(Credentials caller, String id) {
        requireOwn(caller, id);
        return roll.remove(id);
    }

    /** No stickers for made-up IDs: only the inventory assigns them. */
    private void requireOwn(Credentials caller, String id) {
        LabelIds.require(id);
        if (!records.idsOf(caller).contains(id)) {
            throw new DomainException(ErrorType.NOT_FOUND, "There is no item or box " + id + " in this group");
        }
    }
}
