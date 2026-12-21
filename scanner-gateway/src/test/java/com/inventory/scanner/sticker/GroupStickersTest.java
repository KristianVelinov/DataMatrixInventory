package com.inventory.scanner.sticker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.inventory.common.auth.Credentials;
import com.inventory.common.auth.GroupId;
import com.inventory.common.error.DomainException;
import com.inventory.scanner.datamatrix.DataMatrixDecoder;
import com.inventory.scanner.datamatrix.DataMatrixEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GroupStickersTest {

    private static final Credentials CALLER = new Credentials("token", new GroupId(new UUID(0, 1)));

    private final List<RawSticker> file = new ArrayList<>();
    private final StickerService roll = new StickerService(new StickerStore() {
        @Override
        public List<RawSticker> readAll() {
            return List.copyOf(file);
        }

        @Override
        public void writeAll(List<RawSticker> stickers) {
            file.clear();
            file.addAll(stickers);
        }
    }, new DataMatrixEncoder(), new DataMatrixDecoder());

    private final GroupStickers stickers = new GroupStickers(roll, caller -> Set.of("A0000001"));

    @Test
    void showsOwnAndUnreadableStickersOnly() {
        roll.add("A0000002");
        roll.add("A0000001");
        file.add(new RawSticker(List.of(), List.of("101", "010")));

        List<StickerInfo> visible = stickers.list(CALLER);

        assertEquals(2, visible.size());
        assertEquals("A0000001", visible.get(0).id());
        // Positions stay those of the file, so that scanning by position still works.
        assertEquals(2, visible.get(0).position());
        assertEquals(null, visible.get(1).id());
    }

    @Test
    void changesOnlyTheStickersOfOwnRecords() {
        roll.add("A0000002");

        assertTrue(stickers.add(CALLER, "A0000001"));
        assertTrue(stickers.remove(CALLER, "A0000001"));
        assertThrows(DomainException.class, () -> stickers.add(CALLER, "A0000003"));
        assertThrows(DomainException.class, () -> stickers.remove(CALLER, "A0000002"));
        assertEquals(1, file.size());
    }
}
