package com.inventory.documents;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Keeps dependencies pointing inwards, and the service independent of the inventory code. */
class ArchitectureTest {

    private static final Path ROOT = Path.of("src/main/java/com/inventory/documents");

    @Test
    void domainKnowsNothingAboutOuterLayers() throws IOException {
        assertNoImports("domain",
                "documents.application", "documents.persistence", "documents.http", "documents.storage",
                "documents.inventory", "com.inventory.db", "java.sql", "com.fasterxml", "java.nio.file");
    }

    @Test
    void applicationDependsOnlyOnAbstractions() throws IOException {
        assertNoImports("application",
                "documents.persistence", "documents.http", "documents.storage", "documents.inventory",
                "com.inventory.db", "com.inventory.common.http", "com.inventory.common.client",
                "java.sql", "com.fasterxml", "java.nio.file");
    }

    @Test
    void adaptersDoNotKnowEachOther() throws IOException {
        assertNoImports("http", "documents.persistence", "documents.storage", "com.inventory.db", "java.sql");
        assertNoImports("persistence", "documents.http", "documents.storage", "com.inventory.common.http");
        assertNoImports("storage", "documents.http", "documents.persistence", "com.inventory.db");
    }

    @Test
    void usesNoInventoryCode() throws IOException {
        assertNoImports("", "com.inventory.api", "com.inventory.scanner");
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
