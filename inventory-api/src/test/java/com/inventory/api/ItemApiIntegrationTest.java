package com.inventory.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inventory.common.config.Config;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * Real HTTP against a real PostgreSQL. Runs only when INVENTORY_TEST_DB_URL is set, and
 * <b>erases that database's accounts, items and boxes</b>, so its name must end in {@code _test}.
 */
@EnabledIfEnvironmentVariable(named = "INVENTORY_TEST_DB_URL", matches = ".+")
class ItemApiIntegrationTest {

    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static final ObjectMapper JSON = new ObjectMapper();
    private static InventoryApi api;
    private static String url;
    private static String user;
    private static String password;
    private static String token;
    private static String group;

    @BeforeAll
    static void start() throws IOException {
        url = System.getenv("INVENTORY_TEST_DB_URL");
        user = System.getenv().getOrDefault("INVENTORY_TEST_DB_USER", "inventory");
        password = System.getenv().getOrDefault("INVENTORY_TEST_DB_PASSWORD", "inventory");
        String database = url.split("\\?", 2)[0];
        if (!database.endsWith("_test")) {
            throw new IllegalStateException("Refusing to wipe a database whose name does not end in _test");
        }
        api = InventoryApi.start(new Config(Map.of(
                "INVENTORY_PORT", "0",
                "INVENTORY_DB_URL", url,
                "INVENTORY_DB_USER", user,
                "INVENTORY_DB_PASSWORD", password,
                // Never touch the sticker file of a gateway that happens to be running.
                "SCANNER_GATEWAY_URL", "off")));
    }

    @AfterAll
    static void stop() {
        if (api != null) {
            api.close();
        }
    }

    @BeforeEach
    void clean() throws Exception {
        // Everything else refers to one of these two.
        sql("TRUNCATE users, account_groups CASCADE");
        token = null;
        group = null;
        token = expect(201, send("POST", "/api/v1/auth/signup",
                "{\"username\":\"tester\",\"password\":\"test-password\"}")).get("token").asText();
        group = expect(201, send("POST", "/api/v1/groups", "{\"name\":\"Lab\"}")).get("id").asText();
    }

    @Test
    void healthIsUp() throws Exception {
        assertEquals("UP", expect(200, send("GET", "/health", null)).get("status").asText());
    }

    @Test
    void createsAndReadsAnItemWithAllFields() throws Exception {
        HttpResponse<String> response = send("POST", "/api/v1/items", """
                {"title":"Осцилоскоп","description":"Два канала","category":"Уреди","manufacturer":"Rigol",
                 "quantity":1,"notes":"n","purchase":{"date":"2026-03-14","price":699.9,
                 "supplier":"Shop","url":"https://shop.example/p/1"},"placement":{"location":"Бюро"}}""");
        JsonNode created = expect(201, response);
        String id = created.get("id").asText();

        assertTrue(id.matches("A\\d{7}"), id);
        assertEquals("/api/v1/items/" + id, response.headers().firstValue("Location").orElseThrow());
        HttpResponse<String> fetched = send("GET", "/api/v1/items/" + id, null);
        assertEquals(created, expect(200, fetched));
        assertTrue(fetched.body().contains("\"price\":699.90"), fetched.body());
        assertEquals("2026-03-14", created.get("purchase").get("date").asText());
        assertEquals("Бюро", created.get("placement").get("location").asText());
    }

    @Test
    void updatesWithOptimisticLocking() throws Exception {
        JsonNode item = create("Old", null);
        String path = "/api/v1/items/" + item.get("id").asText();
        String update = "{\"version\":0,\"title\":\"New\",\"quantity\":2,\"purchase\":{\"price\":5}}";

        JsonNode updated = expect(200, send("PUT", path, update));

        assertEquals(1, updated.get("version").asLong());
        assertEquals(item.get("createdAt"), updated.get("createdAt"));
        assertTrue(!item.get("updatedAt").equals(updated.get("updatedAt")), "trigger sets updatedAt");
        expect(409, send("PUT", path, update));
        expect(400, send("PUT", path, "{\"title\":\"x\",\"quantity\":2,\"purchase\":{\"price\":5}}"));
    }

    @Test
    void onlyOneOfManyConcurrentUpdatesWins() throws Exception {
        String path = "/api/v1/items/" + create("Contested", null).get("id").asText();
        List<Integer> statuses = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(8)) {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                String body = "{\"version\":0,\"title\":\"Writer " + i + "\",\"quantity\":1,\"purchase\":{\"price\":1}}";
                results.add(pool.submit(() -> send("PUT", path, body).statusCode()));
            }
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
        }

        assertEquals(1, statuses.stream().filter(status -> status == 200).count(), statuses.toString());
        assertEquals(7, statuses.stream().filter(status -> status == 409).count(), statuses.toString());
    }

    @Test
    void concurrentCreationGivesUniqueIds() throws Exception {
        try (var pool = Executors.newFixedThreadPool(16)) {
            List<Future<String>> results = new ArrayList<>();
            for (int i = 0; i < 50; i++) {
                results.add(pool.submit(() -> create("Parallel", null).get("id").asText()));
            }
            List<String> ids = new ArrayList<>();
            for (Future<String> result : results) {
                ids.add(result.get());
            }
            assertEquals(50, ids.stream().distinct().count());
        }
    }

    @Test
    void movingABoxMovesItsItems() throws Exception {
        insertBox("B0000001", "Parts", "Cellar");
        String id = create("Relay", "B0000001").get("id").asText();
        assertEquals("Cellar", list("boxId=B0000001").get("items").get(0).get("location").asText());

        sql("UPDATE boxes SET location = 'Attic' WHERE id = 'B0000001'");

        JsonNode row = list("").get("items").get(0);
        assertEquals("Attic", row.get("location").asText());
        assertEquals("Parts", row.get("boxName").asText());

        JsonNode moved = expect(200, send("PUT", "/api/v1/items/" + id + "/placement", "{\"location\":\"Desk\"}"));
        assertTrue(moved.get("placement").get("boxId").isNull());
        assertEquals(0, list("boxId=B0000001").get("totalItems").asInt());
    }

    @Test
    void databaseProtectsBoxContentsAndIds() throws Exception {
        insertBox("B0000001", "Parts", null);
        String id = create("Relay", "B0000001").get("id").asText();

        assertThrows(SQLException.class, () -> sql("DELETE FROM boxes"));
        assertThrows(SQLException.class, () -> sql("UPDATE items SET id = 'A9999999'"));
        assertThrows(SQLException.class, () -> sql("UPDATE items SET price = 'NaN'"));
        expect(200, send("GET", "/api/v1/items/" + id, null));
    }

    @Test
    void searchesAllWordsIgnoringCaseAlsoInCyrillic() throws Exception {
        String wanted = create("Кондензатор електролитен", null).get("id").asText();
        create("Кондензатор керамичен", null);
        create("Discount 50% off_cable", null);
        create("Discount 500 offXcable", null);

        assertEquals(2, list(q("КОНДЕНЗАТОР")).get("totalItems").asInt());
        assertEquals(wanted, list(q("електрол конден")).get("items").get(0).get("id").asText());
        assertEquals(1, list(q(wanted)).get("totalItems").asInt());
        assertEquals(1, list(q("50%")).get("totalItems").asInt());
        assertEquals(1, list(q("f_c")).get("totalItems").asInt());
        assertEquals(0, list(q("нищо")).get("totalItems").asInt());
    }

    @Test
    void filtersAndPages() throws Exception {
        for (int i = 1; i <= 3; i++) {
            expect(201, send("POST", "/api/v1/items", "{\"title\":\"Part " + i + "\",\"category\":\"Части\","
                    + "\"manufacturer\":\"ACME\",\"quantity\":1,\"purchase\":{\"price\":0}}"));
        }
        create("Other", null);

        JsonNode page = list("category=" + encode("ЧАСТИ") + "&manufacturer=acme&size=2&page=1");

        assertEquals(1, page.get("items").size());
        assertEquals(3, page.get("totalItems").asInt());
        assertEquals(2, page.get("totalPages").asInt());
        JsonNode beyond = list("page=50");
        assertEquals(0, beyond.get("items").size());
        assertEquals(4, beyond.get("totalItems").asInt());
        expect(400, send("GET", "/api/v1/items?size=101", null));
        expect(400, send("GET", "/api/v1/items?page=-1", null));
        expect(400, send("GET", "/api/v1/items?archive=maybe", null));
    }

    @Test
    void archivesAndRestores() throws Exception {
        String id = create("Lamp", null).get("id").asText();

        assertTrue(expect(200, send("POST", "/api/v1/items/" + id + "/archive", null)).get("archived").asBoolean());
        assertEquals(0, list("").get("totalItems").asInt());
        assertEquals(1, list("archive=archived").get("totalItems").asInt());
        assertEquals(1, list("archive=all").get("totalItems").asInt());

        expect(200, send("POST", "/api/v1/items/" + id + "/restore", null));
        assertEquals(1, list("").get("totalItems").asInt());
    }

    @Test
    void deletesAnItemForGoodAndNeverReusesItsId() throws Exception {
        insertBox("B0000001", "Drawer", "Desk");
        String id = create("Mistake", "B0000001").get("id").asText();
        String archived = create("Old", null).get("id").asText();
        expect(200, send("POST", "/api/v1/items/" + archived + "/archive", null));

        assertEquals(204, send("DELETE", "/api/v1/items/" + id, null).statusCode());
        assertEquals(204, send("DELETE", "/api/v1/items/" + archived, null).statusCode());

        expect(404, send("GET", "/api/v1/items/" + id, null));
        expect(404, send("DELETE", "/api/v1/items/" + id, null));
        assertEquals(0, list("archive=all").get("totalItems").asInt());
        // The box it was in is now empty, and the ID stays used.
        assertEquals(204, send("DELETE", "/api/v1/boxes/B0000001", null).statusCode());
        assertTrue(create("Next", null).get("id").asText().compareTo(archived) > 0);
    }

    @Test
    void apiRefusesFuturePurchaseDates() throws Exception {
        LocalDate today = LocalDate.now();
        String path = "/api/v1/items/" + expect(201, send("POST", "/api/v1/items", boughtOn(today, "")))
                .get("id").asText();

        assertEquals("purchase.date", expect(400, send("POST", "/api/v1/items",
                boughtOn(today.plusDays(1), ""))).get("field").asText());
        expect(400, send("PUT", path, boughtOn(today.plusDays(1), ",\"version\":0")));

        assertEquals(1, list("").get("totalItems").asInt());
        assertEquals(today.toString(), expect(200, send("GET", path, null)).get("purchase").get("date").asText());
    }

    @Test
    void databaseRefusesImpossiblePurchaseDates() throws Exception {
        String insert = "INSERT INTO items (group_id, title, quantity, price, purchase_date) VALUES ('"
                + group + "', 'x', 1, 0, %s)";
        sql(insert.formatted("CURRENT_DATE"));
        sql(insert.formatted("NULL"));

        for (String date : new String[] {"CURRENT_DATE + 1", "'infinity'", "'1899-12-31'"}) {
            assertThrows(SQLException.class, () -> sql(insert.formatted(date)), date);
        }
        assertThrows(SQLException.class, () -> sql("UPDATE items SET purchase_date = CURRENT_DATE + 1"));
    }

    @Test
    void reportsErrorsClearly() throws Exception {
        expect(404, send("GET", "/api/v1/items/A9999999", null));
        expect(400, send("GET", "/api/v1/items/nonsense", null));
        expect(404, send("DELETE", "/api/v1/items/A9999999", null));
        expect(405, send("DELETE", "/api/v1/items", null));
        expect(422, send("POST", "/api/v1/items",
                "{\"title\":\"x\",\"quantity\":1,\"purchase\":{\"price\":1},\"placement\":{\"boxId\":\"B0000404\"}}"));

        assertEquals("quantity", expect(400, send("POST", "/api/v1/items",
                "{\"title\":\"x\",\"quantity\":1.5,\"purchase\":{\"price\":1}}")).get("field").asText());
        assertEquals("purchase.price", expect(400, send("POST", "/api/v1/items",
                "{\"title\":\"x\",\"quantity\":1}")).get("field").asText());
        assertEquals("purchase.date", expect(400, send("POST", "/api/v1/items",
                "{\"title\":\"x\",\"quantity\":1,\"purchase\":{\"price\":1,\"date\":\"soon\"}}")).get("field").asText());
        assertEquals(0, list("").get("totalItems").asInt());
    }

    private static String boughtOn(LocalDate date, String extraFields) {
        return "{\"title\":\"x\",\"quantity\":1,\"purchase\":{\"price\":1,\"date\":\"" + date + "\"}"
                + extraFields + "}";
    }

    private static JsonNode create(String title, String boxId) throws Exception {
        String placement = boxId == null ? "" : ",\"placement\":{\"boxId\":\"" + boxId + "\"}";
        return expect(201, send("POST", "/api/v1/items",
                "{\"title\":\"" + title + "\",\"quantity\":1,\"purchase\":{\"price\":1.25}" + placement + "}"));
    }

    private static JsonNode list(String query) throws Exception {
        return expect(200, send("GET", "/api/v1/items?" + query, null));
    }

    private static String q(String text) {
        return "q=" + encode(text);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static HttpResponse<String> send(String method, String path, String body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + api.port() + path))
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body));
        if (body != null) {
            request.header("Content-Type", "application/json");
        }
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (group != null) {
            request.header("X-Group-Id", group);
        }
        return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static JsonNode expect(int status, HttpResponse<String> response) throws IOException {
        assertEquals(status, response.statusCode(), response.body());
        return JSON.readTree(response.body());
    }

    private static void insertBox(String id, String name, String location) throws SQLException {
        String place = location == null ? "NULL" : "'" + location + "'";
        sql("INSERT INTO boxes (id, group_id, name, location) VALUES ('"
                + id + "', '" + group + "', '" + name + "', " + place + ")");
    }

    private static void sql(String statement) throws SQLException {
        try (Connection connection = DriverManager.getConnection(url, user, password);
                Statement jdbc = connection.createStatement()) {
            jdbc.execute(statement);
        }
    }
}
