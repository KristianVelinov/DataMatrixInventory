package com.inventory.desktop.documents;

import java.util.Locale;
import java.util.Set;

/**
 * Decides which stored files may be handed straight to the system. Other members of a group can
 * upload anything, and opening a program or script would run it.
 */
public final class OpenFiles {

    private static final Set<String> HARMLESS = Set.of(
            "pdf", "png", "jpg", "jpeg", "gif", "bmp", "webp", "tif", "tiff",
            "txt", "csv", "docx", "xlsx", "pptx");

    private OpenFiles() {
    }

    public static boolean mayOpen(String fileName) {
        int dot = fileName == null ? -1 : fileName.lastIndexOf('.');
        return dot >= 0 && HARMLESS.contains(fileName.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    /** A name that is safe to create in a folder of this computer. */
    public static String localName(String fileName) {
        String name = fileName == null ? "" : fileName.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").strip();
        // Windows drops trailing dots and spaces, which would change the extension that was checked.
        name = name.replaceAll("[. ]+$", "");
        if (name.isEmpty() || name.matches("(?i)(con|prn|aux|nul|com\\d|lpt\\d)(\\..*)?")) {
            return "file_" + name;
        }
        return name.length() > 120 ? name.substring(name.length() - 120) : name;
    }
}
