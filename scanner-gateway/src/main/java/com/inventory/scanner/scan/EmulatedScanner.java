package com.inventory.scanner.scan;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;
import com.inventory.scanner.sticker.RawSticker;
import com.inventory.scanner.sticker.StickerStore;
import java.util.List;

/**
 * Stands in for a USB scanner by "scanning" the stickers of a {@link StickerStore}: one after
 * another, starting again at the end, or a chosen one.
 */
public final class EmulatedScanner implements ScanSource {

    private final StickerStore stickers;
    private int previous;

    public EmulatedScanner(StickerStore stickers) {
        this.stickers = stickers;
    }

    @Override
    public synchronized Scan next() {
        List<RawSticker> roll = nonEmpty();
        previous = previous >= roll.size() ? 1 : previous + 1;
        return new Scan(previous, roll.get(previous - 1).data());
    }

    /** Scans the sticker at a 1-based position; {@link #next()} then continues after it. */
    @Override
    public synchronized Scan at(int position) {
        List<RawSticker> roll = nonEmpty();
        if (position < 1 || position > roll.size()) {
            throw new DomainException(ErrorType.NOT_FOUND,
                    "There is no sticker at position " + position + "; the file has " + roll.size());
        }
        previous = position;
        return new Scan(position, roll.get(position - 1).data());
    }

    private List<RawSticker> nonEmpty() {
        List<RawSticker> roll = stickers.readAll();
        if (roll.isEmpty()) {
            throw new DomainException(ErrorType.NOT_FOUND, "The sticker file is empty: nothing to scan");
        }
        return roll;
    }
}
