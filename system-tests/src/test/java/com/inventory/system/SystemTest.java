package com.inventory.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.inventory.system.Services.Answer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

/**
 * Base of the end-to-end tests. They run only when INVENTORY_TEST_DB_URL is set, and
 * <b>erase that database's data</b>, so its name must end in {@code _test}.
 */
abstract class SystemTest {

    @TempDir
    Path directory;

    Services services;

    @BeforeEach
    void startServices() throws IOException, SQLException, InterruptedException {
        // Checked here rather than by a class annotation, which subclasses would not inherit.
        String database = System.getenv("INVENTORY_TEST_DB_URL");
        assumeTrue(database != null && !database.isBlank(), "INVENTORY_TEST_DB_URL is not set");
        services = new Services(directory);
        services.wipeDatabase();
        // Most tests act as one person in one group.
        services.actAs(services.signUpWithGroup("owner"));
    }

    @AfterEach
    void stopServices() {
        if (services != null) {
            services.close();
        }
    }

    static JsonNode expect(int status, Answer answer) {
        assertEquals(status, answer.status(), answer.text());
        return answer.body().length == 0 ? null : answer.json();
    }

    String createBox(String name) throws IOException, InterruptedException {
        return expect(201, services.inventory("POST", "/api/v1/boxes", "{\"name\":\"" + name + "\"}"))
                .get("id").asText();
    }

    String createItem(String title, String boxId) throws IOException, InterruptedException {
        String placement = boxId == null ? "" : ",\"placement\":{\"boxId\":\"" + boxId + "\"}";
        return expect(201, services.inventory("POST", "/api/v1/items",
                "{\"title\":\"" + title + "\",\"quantity\":1,\"purchase\":{\"price\":1}" + placement + "}"))
                .get("id").asText();
    }

    /** The IDs the sticker file holds, as decoded by the gateway. */
    List<String> stickerIds() throws IOException, InterruptedException {
        List<String> ids = new ArrayList<>();
        expect(200, services.gateway("GET", "/api/v1/stickers", null))
                .get("stickers")
                .forEach(sticker -> ids.add(sticker.get("id").asText()));
        return ids;
    }

    static List<String> texts(JsonNode array, String field) {
        List<String> values = new ArrayList<>();
        array.forEach(node -> values.add(field == null ? node.asText() : node.get(field).asText()));
        return values;
    }

    static boolean containsFile(Path directory) throws IOException {
        try (var files = Files.walk(directory)) {
            return files.anyMatch(Files::isRegularFile);
        }
    }

    static <T> List<T> concurrently(int times, java.util.concurrent.Callable<T> task) throws Exception {
        List<T> results = new ArrayList<>();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<T>> futures = new ArrayList<>();
            for (int i = 0; i < times; i++) {
                futures.add(executor.submit(task));
            }
            for (Future<T> future : futures) {
                results.add(future.get());
            }
        }
        assertTrue(results.size() == times);
        return results;
    }
}
