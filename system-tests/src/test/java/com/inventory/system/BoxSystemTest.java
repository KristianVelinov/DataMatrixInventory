package com.inventory.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class BoxSystemTest extends SystemTest {

    @Test
    void createsReadsUpdatesAndMovesABox() throws Exception {
        var response = services.inventory("POST", "/api/v1/boxes",
                "{\"name\":\"  Кабели \",\"description\":\"USB\",\"location\":\"Мазе\"}");
        JsonNode created = expect(201, response);
        String id = created.get("id").asText();
        assertTrue(id.matches("B\\d{7}"), id);
        assertEquals("/api/v1/boxes/" + id, response.header("Location"));
        assertEquals("Кабели", created.get("name").asText());
        assertEquals(0, created.get("itemCount").asInt());
        String item = createItem("HDMI кабел", id);

        JsonNode updated = expect(200, services.inventory("PUT", "/api/v1/boxes/" + id,
                "{\"version\":0,\"name\":\"Кабели 2\",\"location\":\"Мазе\"}"));
        assertEquals(1, updated.get("version").asInt());
        assertTrue(updated.get("description").isNull());
        assertEquals(1, updated.get("itemCount").asInt());
        expect(409, services.inventory("PUT", "/api/v1/boxes/" + id, "{\"version\":0,\"name\":\"x\"}"));
        expect(400, services.inventory("PUT", "/api/v1/boxes/" + id, "{\"name\":\"x\"}"));

        JsonNode moved = expect(200, services.inventory("PUT", "/api/v1/boxes/" + id + "/location",
                "{\"location\":\"Таван\"}"));
        assertEquals("Таван", moved.get("location").asText());
        assertEquals(2, moved.get("version").asInt());
        // Moving a box writes only the box: its items are untouched.
        JsonNode stored = expect(200, services.inventory("GET", "/api/v1/items/" + item, null));
        assertEquals(0, stored.get("version").asInt());
        assertEquals(id, stored.get("placement").get("boxId").asText());
        // Repeating a change is not a change.
        assertEquals(2, expect(200, services.inventory("PUT", "/api/v1/boxes/" + id + "/location",
                "{\"location\":\"Таван\"}")).get("version").asInt());
    }

    @Test
    void validatesBoxes() throws Exception {
        for (String body : List.of(
                "{}", "{\"name\":\" \"}", "{\"name\":\"x\",\"colour\":\"red\"}",
                "{\"name\":\"" + "x".repeat(201) + "\"}", "{\"name\":\"x\",\"version\":1}")) {
            expect(400, services.inventory("POST", "/api/v1/boxes", body));
        }
        expect(400, services.inventory("GET", "/api/v1/boxes/A0000001", null));
        expect(404, services.inventory("GET", "/api/v1/boxes/B9999999", null));
        expect(404, services.inventory("DELETE", "/api/v1/boxes/B9999999", null));
        expect(404, services.inventory("GET", "/api/v1/boxes/B9999999/items", null));
    }

    @Test
    void listsContentsAndRefusesToDeleteAFullBox() throws Exception {
        String box = createBox("Инструменти");
        String hammer = createItem("Чук", box);
        String saw = createItem("Трион", box);
        createItem("Лампа", null);
        expect(200, services.inventory("POST", "/api/v1/items/" + saw + "/archive", null));

        JsonNode shown = expect(200, services.inventory("GET", "/api/v1/boxes/" + box, null));
        assertEquals(1, shown.get("itemCount").asInt());
        assertEquals(1, shown.get("archivedItemCount").asInt());
        assertEquals(List.of(hammer), texts(expect(200, services.inventory(
                "GET", "/api/v1/boxes/" + box + "/items", null)).get("items"), "id"));
        assertEquals(2, expect(200, services.inventory(
                "GET", "/api/v1/boxes/" + box + "/items?archive=all", null)).get("totalItems").asInt());

        expect(409, services.inventory("DELETE", "/api/v1/boxes/" + box, null));
        expect(200, services.inventory("PUT", "/api/v1/items/" + hammer + "/placement", "{}"));
        // An archived item still counts: it must not vanish with the box.
        expect(409, services.inventory("DELETE", "/api/v1/boxes/" + box, null));
        expect(200, services.inventory("POST", "/api/v1/items/" + saw + "/restore", null));
        expect(200, services.inventory("PUT", "/api/v1/items/" + saw + "/placement", "{}"));
        expect(204, services.inventory("DELETE", "/api/v1/boxes/" + box, null));
        expect(404, services.inventory("GET", "/api/v1/boxes/" + box, null));
        expect(200, services.inventory("GET", "/api/v1/items/" + hammer, null));
    }

    @Test
    void searchesAndPagesBoxes() throws Exception {
        String winter = createBox("Зимни дрехи");
        String percent = createBox("100% памук");
        createBox("Книги");

        assertEquals(List.of(winter), search("q=" + encode("дрехи ЗИМНИ")));
        assertEquals(List.of(percent), search("q=" + encode("%")));
        assertEquals(List.of(), search("q=_"));
        assertEquals(List.of(winter), search("q=" + winter));
        JsonNode page = expect(200, services.inventory("GET", "/api/v1/boxes?size=2&page=1", null));
        assertEquals(3, page.get("totalItems").asInt());
        assertEquals(2, page.get("totalPages").asInt());
        assertEquals(1, page.get("boxes").size());
        assertEquals(0, expect(200, services.inventory("GET", "/api/v1/boxes?page=9", null))
                .get("boxes").size());
        expect(400, services.inventory("GET", "/api/v1/boxes?size=101", null));
    }

    @Test
    void looksUpItemsAndBoxesByScannedId() throws Exception {
        String box = createBox("Кутия");
        String item = createItem("Нещо", box);

        JsonNode foundItem = expect(200, services.inventory("GET", "/api/v1/records/" + item, null));
        assertEquals("item", foundItem.get("type").asText());
        assertEquals("Нещо", foundItem.get("record").get("title").asText());
        JsonNode foundBox = expect(200, services.inventory("GET", "/api/v1/records/" + box, null));
        assertEquals("box", foundBox.get("type").asText());
        assertEquals(1, foundBox.get("record").get("itemCount").asInt());
        for (String missing : List.of("A9999999", "B9999999")) {
            var answer = services.inventory("GET", "/api/v1/records/" + missing, null);
            expect(404, answer);
            assertTrue(answer.text().contains(missing), answer.text());
        }
        expect(400, services.inventory("GET", "/api/v1/records/C0000001", null));
        expect(400, services.inventory("GET", "/api/v1/records/A1", null));
    }

    private List<String> search(String query) throws Exception {
        return texts(expect(200, services.inventory("GET", "/api/v1/boxes?" + query, null)).get("boxes"), "id");
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
