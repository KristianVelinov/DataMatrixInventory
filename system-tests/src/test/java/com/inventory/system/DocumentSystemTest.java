package com.inventory.system;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.inventory.system.Services.Answer;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class DocumentSystemTest extends SystemTest {

    @Test
    void storesAFileAndReturnsExactlyTheSameBytes() throws Exception {
        String item = createItem("Осцилоскоп", null);
        byte[] content = new byte[700_000];
        new Random(3).nextBytes(content);

        Answer uploaded = services.upload("fileName=" + encode("Гаранция #1 (копие).pdf")
                + "&type=warranty&itemId=" + item, "application/pdf", content);
        JsonNode document = expect(201, uploaded);
        String id = document.get("id").asText();

        assertEquals("/api/v1/documents/" + id, uploaded.header("Location"));
        assertEquals("WARRANTY", document.get("type").asText());
        assertEquals("Гаранция #1 (копие).pdf", document.get("title").asText());
        assertEquals(content.length, document.get("sizeBytes").asInt());
        assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content)),
                document.get("sha256").asText());
        assertEquals(List.of(item), texts(document.get("itemIds"), null));
        assertFalse(document.has("storageKey"));

        Answer download = services.documents("GET", document.get("contentPath").asText(), null);
        assertEquals(200, download.status());
        assertArrayEquals(content, download.body());
        assertEquals("application/pdf", download.header("Content-Type"));
        assertEquals("nosniff", download.header("X-Content-Type-Options"));
        assertTrue(download.header("Content-Disposition").startsWith("attachment;"));
        assertTrue(download.header("Content-Disposition").contains(
                "filename*=UTF-8''%D0%93%D0%B0%D1%80"), download.header("Content-Disposition"));

        expect(204, services.documents("DELETE", "/api/v1/documents/" + id, null));
        expect(404, services.documents("GET", "/api/v1/documents/" + id, null));
        expect(404, services.documents("GET", "/api/v1/documents/" + id + "/content", null));
        assertFalse(containsFile(services.documentDirectory), "the stored file must be gone");
        expect(200, services.inventory("GET", "/api/v1/items/" + item, null));
    }

    @Test
    void rejectsBadUploadsWithoutKeepingAnything() throws Exception {
        byte[] small = {1, 2, 3};

        expect(400, services.upload("type=MANUAL", "text/plain", small));
        expect(400, services.upload("fileName=a.txt", "text/plain", small));
        expect(400, services.upload("fileName=..%2Fa.txt&type=MANUAL", "text/plain", small));
        expect(400, services.upload("fileName=a.txt&type=NOPE", "text/plain", small));
        expect(400, services.upload("fileName=a.txt&type=MANUAL&itemId=B0000001", "text/plain", small));
        expect(400, services.upload("fileName=a.txt&type=MANUAL", "text/plain", new byte[0]));
        expect(422, services.upload("fileName=a.txt&type=MANUAL&itemId=A9999999", "text/plain", small));
        expect(415, services.upload("fileName=a.txt&type=MANUAL", "multipart/form-data; boundary=x", small));
        int limit = Services.MAX_FILE_MB * 1024 * 1024;
        expect(413, services.upload("fileName=a.bin&type=OTHER", "application/octet-stream",
                new byte[limit + 1]));
        // A rejected upload still gets its explanation, even when much is left unsent.
        expect(400, services.upload("fileName=a.bin&type=NOPE", "application/octet-stream", new byte[limit]));

        assertFalse(containsFile(services.documentDirectory));
        assertEquals(0, total(""));
        expect(201, services.upload("fileName=a.bin&type=OTHER", "application/octet-stream", new byte[limit]));
    }

    @Test
    void doesNotTrustTheFormContentTypeOfCommandLineTools() throws Exception {
        JsonNode document = expect(201, services.upload(
                "fileName=a.pdf&type=MANUAL", "application/x-www-form-urlencoded", new byte[] {1}));

        assertEquals("application/octet-stream", document.get("contentType").asText());
    }

    @Test
    void sharesADocumentBetweenItems() throws Exception {
        String first = createItem("Първи", null);
        String second = createItem("Втори", null);
        JsonNode manual = expect(201, services.documents("POST", "/api/v1/documents/links",
                "{\"url\":\"https://example.com/manual\",\"type\":\"MANUAL\",\"title\":\"Ръководство\","
                        + "\"itemIds\":[\"" + first + "\",\"" + first + "\"]}"));
        String id = manual.get("id").asText();
        assertEquals(List.of(first), texts(manual.get("itemIds"), null));
        assertTrue(manual.get("contentPath").isNull());
        String path = "/api/v1/documents/" + id;

        expect(200, services.documents("PUT", path + "/items/" + second, null));
        JsonNode both = expect(200, services.documents("PUT", path + "/items/" + second, null));
        assertEquals(List.of(first, second), texts(both.get("itemIds"), null));
        expect(422, services.documents("PUT", path + "/items/A9999999", null));
        assertEquals(1, total("itemId=" + second));

        assertEquals(List.of(second), texts(expect(200,
                services.documents("DELETE", path + "/items/" + first, null)).get("itemIds"), null));
        expect(200, services.documents("DELETE", path + "/items/" + first, null));
        assertEquals(0, total("itemId=" + first));
        // Without any item the document still exists.
        expect(200, services.documents("DELETE", path + "/items/" + second, null));
        expect(200, services.documents("GET", path, null));
        expect(409, services.documents("GET", path + "/content", null));
    }

    @Test
    void deletingAnItemKeepsItsDocuments() throws Exception {
        String doomed = createItem("Грешен запис", null);
        String kept = createItem("Остава", null);
        JsonNode shared = expect(201, services.upload(
                "fileName=a.txt&type=MANUAL&itemId=" + doomed, "text/plain", new byte[] {1, 2, 3}));
        String path = "/api/v1/documents/" + shared.get("id").asText();
        expect(200, services.documents("PUT", path + "/items/" + kept, null));
        assertEquals(List.of(doomed, kept), stickerIds());

        expect(204, services.inventory("DELETE", "/api/v1/items/" + doomed, null));

        expect(404, services.inventory("GET", "/api/v1/items/" + doomed, null));
        expect(404, services.gateway("GET", "/api/v1/records/" + doomed, null));
        assertEquals(List.of(kept), stickerIds());
        JsonNode remaining = expect(200, services.documents("GET", path, null));
        assertEquals(List.of(kept), texts(remaining.get("itemIds"), null));
        assertEquals(0, total("itemId=" + doomed));
        assertArrayEquals(new byte[] {1, 2, 3},
                services.documents("GET", path + "/content", null).body());
        expect(422, services.documents("PUT", path + "/items/" + doomed, null));

        // The last item goes as well: the document stays in the library.
        expect(204, services.inventory("DELETE", "/api/v1/items/" + kept, null));
        assertEquals(List.of(), texts(expect(200, services.documents("GET", path, null)).get("itemIds"), null));
        assertEquals(1, total(""));
    }

    @Test
    void validatesAndEditsLinks() throws Exception {
        for (String body : List.of(
                "{\"url\":\"http://example.com\",\"type\":\"MANUAL\",\"title\":\"x\"}",
                "{\"type\":\"MANUAL\",\"title\":\"x\"}",
                "{\"url\":\"https://example.com\",\"title\":\"x\"}",
                "{\"url\":\"https://example.com\",\"type\":\"MANUAL\"}",
                "{\"url\":\"https://example.com\",\"type\":\"MANUAL\",\"title\":\"x\",\"itemIds\":[null]}")) {
            expect(400, services.documents("POST", "/api/v1/documents/links", body));
        }
        expect(422, services.documents("POST", "/api/v1/documents/links",
                "{\"url\":\"https://example.com\",\"type\":\"MANUAL\",\"title\":\"x\",\"itemIds\":[\"A9999999\"]}"));
        assertEquals(0, total(""));

        String id = expect(201, services.documents("POST", "/api/v1/documents/links",
                "{\"url\":\"https://example.com/old\",\"type\":\"MANUAL\",\"title\":\"x\"}")).get("id").asText();
        String path = "/api/v1/documents/" + id;
        JsonNode updated = expect(200, services.documents("PUT", path,
                "{\"version\":0,\"url\":\"https://example.com/new\",\"type\":\"specification\",\"title\":\"y\"}"));
        assertEquals(1, updated.get("version").asInt());
        assertEquals("SPECIFICATION", updated.get("type").asText());
        assertEquals("https://example.com/new", updated.get("url").asText());
        expect(409, services.documents("PUT", path,
                "{\"version\":0,\"url\":\"https://example.com\",\"type\":\"MANUAL\",\"title\":\"z\"}"));
        expect(400, services.documents("PUT", path, "{\"version\":1,\"type\":\"MANUAL\",\"title\":\"z\"}"));
        expect(400, services.documents("GET", "/api/v1/documents/not-a-uuid", null));
    }

    @Test
    void searchesDocuments() throws Exception {
        expect(201, services.upload("fileName=receipt-2026.txt&type=RECEIPT&title=" + encode("Касова бележка"),
                "text/plain", new byte[] {1}));
        expect(201, services.documents("POST", "/api/v1/documents/links",
                "{\"url\":\"https://rigol.example/ds1054\",\"type\":\"SPECIFICATION\",\"title\":\"Datasheet\"}"));

        assertEquals(2, total(""));
        assertEquals(1, total("type=receipt"));
        assertEquals(1, total("q=" + encode("БЕЛЕЖКА receipt")));
        assertEquals(1, total("q=rigol"));
        assertEquals(0, total("q=" + encode("%")));
        JsonNode page = expect(200, services.documents("GET", "/api/v1/documents?size=1", null));
        assertEquals(2, page.get("totalPages").asInt());
        assertEquals("Datasheet", page.get("documents").get(0).get("title").asText(), "newest first");
    }

    @Test
    void saysSoWhenItemsCannotBeChecked() throws Exception {
        String item = createItem("Нещо", null);
        services.stopInventory();

        expect(503, services.upload("fileName=a.txt&type=OTHER&itemId=" + item, "text/plain", new byte[] {1}));
        // Neither can the caller be checked, so even documents without items have to wait.
        expect(503, services.upload("fileName=a.txt&type=OTHER", "text/plain", new byte[] {1}));
        assertFalse(containsFile(services.documentDirectory));
    }

    private int total(String query) throws Exception {
        return expect(200, services.documents("GET", "/api/v1/documents?" + query, null))
                .get("totalItems").asInt();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
