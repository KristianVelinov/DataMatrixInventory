package com.inventory.scanner.sticker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.InvalidValueException;
import com.inventory.scanner.datamatrix.DataMatrixDecoder;
import com.inventory.scanner.datamatrix.DataMatrixEncoder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StickerServiceTest {

    private final DataMatrixEncoder encoder = new DataMatrixEncoder();

    @TempDir
    Path directory;

    private Path file;
    private StickerService stickers;

    @BeforeEach
    void setUp() {
        file = directory.resolve("new/folder/stickers.txt");
        stickers = new StickerService(new FileStickerStore(file), encoder, new DataMatrixDecoder());
    }

    @Test
    void aMissingFileIsAnEmptyRoll() {
        assertEquals(List.of(), stickers.list());
    }

    @Test
    void addsEachStickerOnceAsTwelveRowsOfBits() throws IOException {
        assertTrue(stickers.add("A0000001"));
        assertFalse(stickers.add("A0000001"));
        assertTrue(stickers.add("B0000001"));

        assertEquals(List.of("A0000001", "B0000001"), ids());
        List<String> data = Files.readAllLines(file).stream()
                .filter(line -> line.matches("[01]+"))
                .toList();
        assertEquals(24, data.size());
        assertTrue(data.stream().allMatch(line -> line.length() == 12));
        try (Stream<Path> files = Files.list(file.getParent())) {
            assertEquals(List.of(file), files.toList(), "temporary files must not remain");
        }
    }

    @Test
    void removesStickersByWhatTheyDecodeTo() {
        stickers.add("A0000001");
        stickers.add("A0000002");

        assertTrue(stickers.remove("A0000001"));
        assertFalse(stickers.remove("A0000001"));

        assertEquals(List.of("A0000002"), ids());
    }

    @Test
    void refusesAnythingThatIsNotAnId() {
        for (String bad : List.of("", "C0000001", "A1", "A00000001", "a0000001")) {
            assertThrows(InvalidValueException.class, () -> stickers.add(bad), bad);
        }
    }

    @Test
    void synchroniseKeepsGoodStickersAndRepairsTheRest() throws IOException {
        // A hand-made one-line 100-bit sticker without a finder pattern is fine too.
        List<String> rows = encoder.encode("A0000002").rows();
        StringBuilder region = new StringBuilder();
        rows.subList(1, 11).forEach(row -> region.append(row, 1, 11));
        stickers.add("A0000001");
        stickers.add("A0000009");
        Files.writeString(file, Files.readString(file)
                + "\n# kept by hand\n" + region
                + "\n\n" + String.join("\n", encoder.encode("A0000001").rows())
                + "\n\n111\n000\n");

        SyncReport report = stickers.synchronise(List.of("A0000002", "A0000001", "B0000003"));

        assertEquals(new SyncReport(3, List.of("B0000003"), List.of("A0000009"), 1, 1), report);
        assertEquals(List.of("A0000001", "A0000002", "B0000003"), ids());
        assertTrue(Files.readString(file).contains("# kept by hand\n" + region));
        assertEquals(new SyncReport(3, List.of(), List.of(), 0, 0),
                stickers.synchronise(List.of("A0000001", "A0000002", "B0000003")));
    }

    @Test
    void synchroniseWithNothingClearsTheRoll() {
        stickers.add("A0000001");

        assertEquals(List.of("A0000001"), stickers.synchronise(List.of()).removed());
        assertEquals(List.of(), stickers.list());
    }

    @Test
    void anInvalidIdLeavesTheFileUntouched() {
        stickers.add("A0000001");

        assertThrows(InvalidValueException.class, () -> stickers.synchronise(List.of("A0000002", "bad")));

        assertEquals(List.of("A0000001"), ids());
    }

    @Test
    void reportsUnreadableEntriesWithTheirPosition() throws IOException {
        stickers.add("A0000001");
        Files.writeString(file, Files.readString(file) + "\nhello\n");

        StickerInfo broken = stickers.list().get(1);

        assertEquals(2, broken.position());
        assertEquals(null, broken.id());
        assertTrue(broken.problem().contains("0 and 1"));
    }

    @Test
    void saysWhenTheFileIsNotUtf8() throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, "101010101010", StandardCharsets.UTF_16);

        DomainException error = assertThrows(DomainException.class, stickers::list);

        assertTrue(error.getMessage().contains("UTF-8"));
        assertThrows(DomainException.class, () -> stickers.add("A0000001"));
    }

    @Test
    void severalOneLineStickersNeedNoBlankLines() throws IOException {
        String first = String.join("", encoder.encode("A0000001").rows());
        String second = String.join("", encoder.encode("A0000002").rows());
        Files.createDirectories(file.getParent());
        Files.writeString(file, "\uFEFF" + first + "\r\n" + second + "\r\n");

        assertEquals(List.of("A0000001", "A0000002"), ids());
    }

    @Test
    void concurrentAddsLoseNothing() {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 1; i <= 50; i++) {
                String id = "A%07d".formatted(i);
                executor.submit(() -> stickers.add(id));
            }
        }
        assertEquals(50, stickers.list().size());
    }

    private List<String> ids() {
        return stickers.list().stream().map(StickerInfo::id).toList();
    }
}
