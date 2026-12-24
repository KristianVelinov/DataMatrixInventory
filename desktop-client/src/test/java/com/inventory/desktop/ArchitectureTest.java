package com.inventory.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Keeps dependencies pointing inwards. A failure here means a layer was bypassed. */
class ArchitectureTest {

    private static final Path ROOT = Path.of("src/main/java/com/inventory/desktop");
    private static final List<String> SCREENS =
            List.of("account", "auth", "boxes", "documents", "group", "items", "labels", "scan", "shell");

    @Test
    void theClientReachesTheSystemOnlyOverHttp() throws IOException {
        // The client library is the only way to the services; the database is never used directly.
        assertNoImports("", "java.sql", "java.net.http", "com.fasterxml", "com.inventory.api",
                "com.inventory.documents.", "com.inventory.scanner", "com.inventory.identity",
                "com.inventory.common", "com.inventory.db");
    }

    @Test
    void sharedControlsKnowNoScreen() throws IOException {
        assertNoImports("ui", SCREENS.stream()
                .map(screen -> "com.inventory.desktop." + screen + ".")
                .toArray(String[]::new));
    }

    @Test
    void screensDoNotDependOnTheWindowAroundThem() throws IOException {
        for (String screen : SCREENS) {
            if (!screen.equals("shell")) {
                assertNoImports(screen, "com.inventory.desktop.shell.", "com.inventory.desktop.DesktopApp");
            }
        }
    }

    private static void assertNoImports(String folder, String... forbidden) throws IOException {
        List<Path> sources;
        try (Stream<Path> files = Files.walk(ROOT.resolve(folder))) {
            sources = files.filter(file -> file.toString().endsWith(".java")).toList();
        }
        assertFalse(sources.isEmpty(), "No sources found in " + folder);
        for (Path source : sources) {
            List<String> violations = Files.readAllLines(source).stream()
                    .filter(line -> line.startsWith("import "))
                    .filter(line -> Stream.of(forbidden).anyMatch(line::contains))
                    .toList();
            assertEquals(List.of(), violations, source.toString());
        }
    }
}
