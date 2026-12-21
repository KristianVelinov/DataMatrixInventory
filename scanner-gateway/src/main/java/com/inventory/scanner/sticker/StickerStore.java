package com.inventory.scanner.sticker;

import java.util.List;

/** Storage of the emulated printed stickers. */
public interface StickerStore {

    List<RawSticker> readAll();

    /** Replaces the whole content atomically. */
    void writeAll(List<RawSticker> stickers);
}
