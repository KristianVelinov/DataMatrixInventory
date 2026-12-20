package com.inventory.api;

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

    private static final Path ROOT = Path.of("src/main/java/com/inventory/api");
    private static final List<String> FEATURES = List.of("item", "box");

    @Test
    void domainKnowsNothingAboutOuterLayers() throws IOException {
        for (String feature : FEATURES) {
            assertNoImports(feature + "/domain",
                    ".application.", ".persistence.", ".http.", "com.inventory.db",
                    "java.sql", "com.fasterxml");
        }
    }

    @Test
    void applicationDependsOnlyOnAbstractions() throws IOException {
        for (String folder : List.of("item/application", "box/application")) {
            assertNoImports(folder,
                    ".persistence.", ".http.", ".gateway.", "com.inventory.db",
                    "com.inventory.common.client", "java.sql", "com.fasterxml");
        }
    }

    @Test
    void httpAndPersistenceDoNotKnowEachOther() throws IOException {
        for (String feature : List.of("item", "box", "label")) {
            assertNoImports(feature + "/http", ".persistence.", ".gateway.", "com.inventory.db", "java.sql");
            assertNoImports(feature + "/persistence", ".http.", ".gateway.", "com.inventory.common.http");
        }
    }

    @Test
    void boxesDoNotDependOnItems() throws IOException {
        assertNoImports("box", "com.inventory.api.item.");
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
