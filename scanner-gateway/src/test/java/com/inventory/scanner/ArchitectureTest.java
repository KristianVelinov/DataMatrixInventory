package com.inventory.scanner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The gateway decodes and passes on. It must not grow inventory logic or database access. */
class ArchitectureTest {

    private static final Path ROOT = Path.of("src/main/java/com/inventory/scanner");

    @Test
    void hasNoDatabaseAccessAndNoInventoryCode() throws IOException {
        assertNoImports("", "java.sql", "javax.sql", "com.inventory.db", "com.inventory.api",
                "com.inventory.documents");
    }

    @Test
    void theCodecStandsAlone() throws IOException {
        assertNoImports("datamatrix", "com.inventory.scanner.frame", "com.inventory.scanner.sticker",
                "com.inventory.scanner.scan", "com.inventory.scanner.label", "com.inventory.scanner.http",
                "com.inventory.common.http", "java.nio.file", "java.net");
    }

    @Test
    void onlyTheHttpPackageKnowsAboutRequests() throws IOException {
        for (String part : List.of("frame", "sticker", "scan", "label")) {
            assertNoImports(part, "com.inventory.common.http", "com.inventory.scanner.http");
        }
    }

    @Test
    void httpUsesTheScanSourceInterfaceNotAConcreteScanner() throws IOException {
        assertNoImports("http", "com.inventory.scanner.scan.EmulatedScanner");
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
