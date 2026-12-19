package com.inventory.identity;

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

    private static final Path ROOT = Path.of("src/main/java/com/inventory/identity");

    @Test
    void domainKnowsNothingAboutOuterLayers() throws IOException {
        assertNoImports("domain", ".application.", ".persistence.", ".http.", ".security.",
                "com.inventory.db", "java.sql", "com.fasterxml");
    }

    @Test
    void applicationDependsOnlyOnAbstractions() throws IOException {
        assertNoImports("application", ".persistence.", ".http.", ".security.", "com.inventory.db",
                "java.sql", "javax.crypto", "com.fasterxml");
    }

    @Test
    void outerLayersDoNotKnowEachOther() throws IOException {
        assertNoImports("http", ".persistence.", ".security.", "com.inventory.db", "java.sql");
        assertNoImports("persistence", ".http.", ".security.", "com.inventory.common.http");
        assertNoImports("security", ".http.", ".persistence.", "com.inventory.db", "java.sql");
    }

    @Test
    void knowsNothingAboutItemsOrDocuments() throws IOException {
        assertNoImports("", "com.inventory.api", "com.inventory.documents", "com.inventory.scanner");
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
