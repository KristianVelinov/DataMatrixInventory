package com.inventory.scanner.sticker;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;
import com.inventory.scanner.frame.BitFrame;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.LockSupport;

/**
 * A text file of bit patterns. Stickers are separated by blank lines; {@code #} starts a
 * comment. A sticker is a block of rows, or a single line holding the whole symbol.
 */
public final class FileStickerStore implements StickerStore {

    private static final String HEADER = """
            # Emulated Data Matrix stickers read by scanner-gateway.
            # One block per sticker: 12 rows of 12 modules, 1 = dark. Blank lines separate stickers.
            """;
    private static final int ATTEMPTS = 5;

    private final Path file;

    public FileStickerStore(Path file) {
        this.file = file.toAbsolutePath();
    }

    public Path file() {
        return file;
    }

    @Override
    public List<RawSticker> readAll() {
        List<String> content;
        try {
            content = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (NoSuchFileException e) {
            return new ArrayList<>();
        } catch (CharacterCodingException e) {
            // Typically saved as UTF-16 by an editor or a shell redirection.
            throw new DomainException(ErrorType.UNPROCESSABLE, "The sticker file is not UTF-8 text");
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read the sticker file " + file, e);
        }
        List<RawSticker> stickers = new ArrayList<>();
        List<String> comments = new ArrayList<>();
        List<String> lines = new ArrayList<>();
        for (String line : content) {
            String text = line.replace("\uFEFF", "").strip();
            if (text.isEmpty()) {
                addBlock(stickers, comments, lines);
            } else if (text.startsWith("#")) {
                if (!lines.isEmpty()) {
                    addBlock(stickers, comments, lines);
                }
                comments.add(text);
            } else {
                lines.add(text);
            }
        }
        addBlock(stickers, comments, lines);
        return stickers;
    }

    /** Ends the current block. Comments without data, such as the header, are dropped. */
    private static void addBlock(List<RawSticker> stickers, List<String> comments, List<String> lines) {
        if (!lines.isEmpty() && lines.stream().allMatch(BitFrame::isWholeSymbol)) {
            for (int i = 0; i < lines.size(); i++) {
                stickers.add(new RawSticker(i == 0 ? comments : List.of(), List.of(lines.get(i))));
            }
        } else if (!lines.isEmpty()) {
            stickers.add(new RawSticker(comments, lines));
        }
        comments.clear();
        lines.clear();
    }

    @Override
    public void writeAll(List<RawSticker> stickers) {
        StringBuilder text = new StringBuilder(HEADER);
        for (RawSticker sticker : stickers) {
            text.append('\n');
            sticker.comments().forEach(line -> text.append(line).append('\n'));
            sticker.lines().forEach(line -> text.append(line).append('\n'));
        }
        try {
            Files.createDirectories(file.getParent());
            // Write beside the target and rename, so a crash cannot leave half a file.
            Path temporary = Files.createTempFile(file.getParent(), "stickers", ".tmp");
            try {
                Files.writeString(temporary, text, StandardCharsets.UTF_8);
                replace(temporary);
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write the sticker file " + file, e);
        }
    }

    /** Windows refuses for a moment while another program, such as a virus scanner, reads the file. */
    private void replace(Path temporary) throws IOException {
        for (int attempt = 1; ; attempt++) {
            try {
                move(temporary);
                return;
            } catch (AccessDeniedException e) {
                if (attempt == ATTEMPTS) {
                    throw e;
                }
                LockSupport.parkNanos(Duration.ofMillis(20L * attempt).toNanos());
            }
        }
    }

    private void move(Path temporary) throws IOException {
        try {
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
