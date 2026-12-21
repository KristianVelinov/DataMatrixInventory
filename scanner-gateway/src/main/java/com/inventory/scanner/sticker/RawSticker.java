package com.inventory.scanner.sticker;

import java.util.List;

/**
 * One entry of the sticker roll, kept exactly as stored.
 *
 * @param comments {@code #} lines preceding the data
 * @param lines    the module data; not necessarily valid
 */
public record RawSticker(List<String> comments, List<String> lines) {

    public RawSticker {
        comments = List.copyOf(comments);
        lines = List.copyOf(lines);
    }

    public String data() {
        return String.join("\n", lines);
    }
}
