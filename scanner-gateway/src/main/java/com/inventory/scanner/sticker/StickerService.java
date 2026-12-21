package com.inventory.scanner.sticker;

import com.inventory.scanner.datamatrix.DataMatrixDecoder;
import com.inventory.scanner.datamatrix.DataMatrixEncoder;
import com.inventory.scanner.datamatrix.DecodedSymbol;
import com.inventory.scanner.datamatrix.DecodingException;
import com.inventory.scanner.frame.BitFrame;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Maintains the sticker roll. What a sticker says is always decided by decoding its bits, never
 * by its comment. Methods are synchronised because each one reads, changes and rewrites the roll.
 */
public final class StickerService {

    private final StickerStore store;
    private final DataMatrixEncoder encoder;
    private final DataMatrixDecoder decoder;

    public StickerService(StickerStore store, DataMatrixEncoder encoder, DataMatrixDecoder decoder) {
        this.store = store;
        this.encoder = encoder;
        this.decoder = decoder;
    }

    public synchronized List<StickerInfo> list() {
        List<RawSticker> stickers = store.readAll();
        List<StickerInfo> result = new ArrayList<>(stickers.size());
        for (int i = 0; i < stickers.size(); i++) {
            try {
                DecodedSymbol symbol = decode(stickers.get(i));
                result.add(new StickerInfo(i + 1, symbol.text(), symbol.correctedCodewords(), null));
            } catch (DecodingException e) {
                result.add(new StickerInfo(i + 1, null, 0, e.getMessage()));
            }
        }
        return result;
    }

    /** Makes sure a sticker for the ID exists. Returns {@code true} if one was added. */
    public synchronized boolean add(String id) {
        LabelIds.require(id);
        List<RawSticker> stickers = new ArrayList<>(store.readAll());
        if (stickers.stream().anyMatch(sticker -> id.equals(readId(sticker)))) {
            return false;
        }
        stickers.add(print(id));
        store.writeAll(stickers);
        return true;
    }

    /** Removes every sticker that reads as the ID. Returns {@code true} if there was one. */
    public synchronized boolean remove(String id) {
        LabelIds.require(id);
        List<RawSticker> stickers = new ArrayList<>(store.readAll());
        if (!stickers.removeIf(sticker -> id.equals(readId(sticker)))) {
            return false;
        }
        store.writeAll(stickers);
        return true;
    }

    /**
     * Makes the roll hold exactly one readable sticker per given ID. Readable stickers that are
     * still wanted are kept as they are; everything else is dropped.
     */
    public synchronized SyncReport synchronise(Collection<String> ids) {
        Set<String> missing = new TreeSet<>();
        ids.forEach(id -> missing.add(LabelIds.require(id)));
        Set<String> wanted = Set.copyOf(missing);

        List<RawSticker> kept = new ArrayList<>();
        Set<String> removed = new LinkedHashSet<>();
        int unreadable = 0;
        int duplicates = 0;
        for (RawSticker sticker : store.readAll()) {
            String id = readId(sticker);
            if (id == null) {
                unreadable++;
            } else if (!wanted.contains(id)) {
                removed.add(id);
            } else if (missing.remove(id)) {
                kept.add(sticker);
            } else {
                duplicates++;
            }
        }
        missing.forEach(id -> kept.add(print(id)));
        store.writeAll(kept);
        return new SyncReport(kept.size(), List.copyOf(missing), List.copyOf(removed), unreadable, duplicates);
    }

    private RawSticker print(String id) {
        return new RawSticker(List.of("# " + id), encoder.encode(id).rows());
    }

    private DecodedSymbol decode(RawSticker sticker) {
        DecodedSymbol symbol = decoder.decode(BitFrame.parse(sticker.data()));
        if (!LabelIds.isValid(symbol.text())) {
            throw new DecodingException("The symbol does not contain an inventory ID");
        }
        return symbol;
    }

    private String readId(RawSticker sticker) {
        try {
            return decode(sticker).text();
        } catch (DecodingException e) {
            return null;
        }
    }
}
