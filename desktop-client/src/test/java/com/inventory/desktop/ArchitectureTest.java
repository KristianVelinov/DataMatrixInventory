package com.inventory.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Keeps dependencies pointing inwards. A failure here means a layer was bypassed. */
class ArchitectureTest {

    private static final Path ROOT = Path.of("src/main/java/com/inventory/desktop");
    private static final Pattern PACKAGE_IMPORT = Pattern.compile("^import com\\.inventory\\.desktop\\.([a-z]+)\\.");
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

    @Test
    void piecesSharedBetweenScreensKnowNoScreen() throws IOException {
        // What two screens both use lives in "shared"; if it knew a screen, the two would be tied together.
        assertNoImports("shared", Stream.concat(
                SCREENS.stream().map(screen -> "com.inventory.desktop." + screen + "."),
                Stream.of("com.inventory.desktop.DesktopApp")).toArray(String[]::new));
    }

    @Test
    void packagesDoNotDependOnEachOtherInACircle() throws IOException {
        Map<String, Set<String>> uses = importsBetweenPackages();
        for (String start : uses.keySet()) {
            assertFalse(reaches(uses, start, start, new HashSet<>()), "circular dependency through " + start);
        }
    }

    /** For each package of the client, the other packages of the client it imports from. */
    private static Map<String, Set<String>> importsBetweenPackages() throws IOException {
        Map<String, Set<String>> uses = new TreeMap<>();
        List<Path> folders;
        try (Stream<Path> children = Files.list(ROOT)) {
            folders = children.filter(Files::isDirectory).toList();
        }
        for (Path folder : folders) {
            String name = folder.getFileName().toString();
            Set<String> imported = new HashSet<>();
            try (Stream<Path> files = Files.walk(folder)) {
                for (Path source : files.filter(file -> file.toString().endsWith(".java")).toList()) {
                    for (String line : Files.readAllLines(source)) {
                        Matcher match = PACKAGE_IMPORT.matcher(line);
                        if (match.find() && !match.group(1).equals(name)) {
                            imported.add(match.group(1));
                        }
                    }
                }
            }
            uses.put(name, imported);
        }
        return uses;
    }

    private static boolean reaches(Map<String, Set<String>> uses, String from, String target, Set<String> seen) {
        for (String next : uses.getOrDefault(from, Set.of())) {
            if (next.equals(target) || (seen.add(next) && reaches(uses, next, target, seen))) {
                return true;
            }
        }
        return false;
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
