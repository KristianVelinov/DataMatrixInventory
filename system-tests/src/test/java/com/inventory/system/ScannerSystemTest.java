package com.inventory.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.inventory.system.Services.Answer;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScannerSystemTest extends SystemTest {

    @Test
    void newItemsAndBoxesAreWrittenToTheStickerFileAtOnce() throws Exception {
        String box = createBox("Кутия");
        assertEquals(List.of(box), stickerIds());
        String item = createItem("Нещо", box);
        assertEquals(List.of(box, item), stickerIds());
        assertEquals(24, bitRows().size());

        // A rejected item gets no sticker.
        expect(422, services.inventory("POST", "/api/v1/items",
                "{\"title\":\"x\",\"quantity\":1,\"purchase\":{\"price\":1},"
                        + "\"placement\":{\"boxId\":\"B9999999\"}}"));
        assertEquals(List.of(box, item), stickerIds());

        String spare = createBox("Празна");
        expect(204, services.inventory("DELETE", "/api/v1/boxes/" + spare, null));
        expect(200, services.inventory("POST", "/api/v1/items/" + item + "/archive", null));
        assertEquals(List.of(box, item), stickerIds(), "an archived item keeps its sticker");
    }

    @Test
    void concurrentCreationLosesNoSticker() throws Exception {
        List<String> created = concurrently(30, () -> createItem("x", null));

        assertEquals(created.stream().sorted().toList(), stickerIds().stream().sorted().toList());
    }

    @Test
    void scansStickersOneAfterAnotherAndReturnsTheRecords() throws Exception {
        String box = createBox("Кутия");
        String item = createItem("Осцилоскоп", box);

        JsonNode first = expect(200, services.gateway("POST", "/api/v1/scans", null));
        assertEquals(box, first.get("id").asText());
        assertEquals("FOUND", first.get("status").asText());
        assertEquals("box", first.get("record").get("type").asText());
        JsonNode second = expect(200, services.gateway("POST", "/api/v1/scans", null));
        assertEquals(item, second.get("id").asText());
        assertEquals("Осцилоскоп", second.get("record").get("record").get("title").asText());
        assertEquals(box, expect(200, services.gateway("POST", "/api/v1/scans", null)).get("id").asText());
        assertEquals(item, expect(200, services.gateway("POST", "/api/v1/scans", "{\"position\":2}"))
                .get("id").asText());
        expect(404, services.gateway("POST", "/api/v1/scans", "{\"position\":3}"));
    }

    @Test
    void scansRawBitsAndReportsProblems() throws Exception {
        String item = createItem("Нещо", null);
        List<String> rows = bitRows();

        // 144 bits, 100 bits, and upside down
        assertEquals(item, scanRaw(String.join("\n", rows)).get("id").asText());
        StringBuilder region = new StringBuilder();
        rows.subList(1, 11).forEach(row -> region.append(row, 1, 11));
        assertEquals(item, scanRaw(region.toString()).get("id").asText());
        String turned = new StringBuilder(String.join("", rows)).reverse().toString();
        JsonNode upsideDown = scanRaw(turned);
        assertEquals(item, upsideDown.get("id").asText());
        assertEquals(180, upsideDown.get("rotation").asInt());

        expect(422, services.gatewayText("/api/v1/scans/raw", "0101"));
        expect(422, services.gatewayText("/api/v1/scans/raw", "0".repeat(144)));
        expect(415, services.gateway("POST", "/api/v1/scans/raw", "{}"));
    }

    @Test
    void anUnknownIdIsReportedAndNothingIsCreated() throws Exception {
        // A sticker of no record, as left behind if removing it once failed.
        expect(200, services.gatewayInternal("PUT", "/internal/v1/stickers/A9999999", null));

        JsonNode result = expect(200, services.gateway("POST", "/api/v1/scans", null));

        assertEquals("UNKNOWN_ID", result.get("status").asText());
        assertEquals("A9999999", result.get("id").asText());
        assertTrue(result.get("record").isNull());
        // Nobody can make one up either.
        expect(404, services.gateway("PUT", "/api/v1/stickers/A8888888", null));
        assertEquals(0, expect(200, services.inventory("GET", "/api/v1/items", null))
                .get("totalItems").asInt());
    }

    @Test
    void saysThatSignInsCannotBeCheckedWhenTheInventoryIsDown() throws Exception {
        createItem("Нещо", null);
        services.stopInventory();

        // The accounts live there, so nobody can be let in.
        expect(503, services.gateway("POST", "/api/v1/scans", null));
        expect(503, services.gateway("GET", "/api/v1/stickers", null));
        expect(200, services.gateway("GET", "/health", null));
    }

    @Test
    void refreshRemovesUnusedStickersAndCreatesMissingOnes() throws Exception {
        String box = createBox("Кутия");
        String kept = createItem("пази", null);
        String lost = createItem("липсва", null);
        expect(200, services.inventory("POST", "/api/v1/items/" + kept + "/archive", null));
        expect(200, services.gateway("DELETE", "/api/v1/stickers/" + lost, null));
        expect(200, services.gatewayInternal("PUT", "/internal/v1/stickers/A9999999", null));
        Files.writeString(services.stickerFile,
                Files.readString(services.stickerFile) + "\n# scratched\n000\n111\n");

        JsonNode report = expect(200, services.inventory("POST", "/api/v1/labels/refresh", null));

        assertEquals(3, report.get("total").asInt());
        assertEquals(List.of(lost), texts(report.get("added"), null));
        assertEquals(List.of("A9999999"), texts(report.get("removed"), null));
        assertEquals(1, report.get("unreadableRemoved").asInt());
        assertEquals(List.of(kept, box, lost).stream().sorted().toList(),
                stickerIds().stream().sorted().toList());

        Files.delete(services.stickerFile);
        assertEquals(3, expect(200, services.inventory("POST", "/api/v1/labels/refresh", null))
                .get("added").size());
    }

    @Test
    void theInventoryKeepsWorkingWithoutTheGatewayAndCatchesUpLater() throws Exception {
        services.stopGateway();

        String box = createBox("Кутия");
        String item = createItem("Нещо", box);
        expect(503, services.inventory("POST", "/api/v1/labels/refresh", null));

        services.startGateway();
        assertEquals(List.of(), stickerIds());
        expect(200, services.inventory("POST", "/api/v1/labels/refresh", null));
        assertEquals(List.of(item, box), stickerIds());
    }

    @Test
    void downloadsLabelsWithoutCreatingRecords() throws Exception {
        for (String[] format : new String[][] {
                {"svg", "image/svg+xml", "<svg"}, {"pdf", "application/pdf", "%PDF"}, {"png", "image/png", "PNG"}}) {
            Answer label = services.gateway("GET", "/api/v1/labels/A0000007?format=" + format[0], null);
            assertEquals(200, label.status(), label.text());
            assertEquals(format[1], label.header("Content-Type"));
            assertTrue(label.header("Content-Disposition").contains("A0000007." + format[0]));
            assertTrue(new String(label.body(), StandardCharsets.ISO_8859_1).contains(format[2]));
        }
        assertEquals("image/svg+xml",
                services.gateway("GET", "/api/v1/labels/B0000007", null).header("Content-Type"));
        expect(400, services.gateway("GET", "/api/v1/labels/C0000007", null));
        expect(400, services.gateway("GET", "/api/v1/labels/A0000007?format=bmp", null));
        expect(400, services.gateway("GET", "/api/v1/labels/A0000007?moduleMm=abc", null));
        expect(400, services.gateway("GET", "/api/v1/labels/A0000007?caption=yes", null));
        assertEquals(List.of(), stickerIds());
        expect(404, services.inventory("GET", "/api/v1/items/A0000007", null));
    }

    @Test
    void theStickerListMustBeSentExplicitly() throws Exception {
        createItem("Нещо", null);

        expect(400, services.gatewayInternal("PUT", "/internal/v1/stickers", "{}"));
        expect(400, services.gatewayInternal("PUT", "/internal/v1/stickers", "{\"ids\":[null]}"));
        // Users cannot replace the file, which all groups share.
        expect(405, services.gateway("PUT", "/api/v1/stickers", "{\"ids\":[]}"));
        expect(403, services.gateway("PUT", "/internal/v1/stickers", "{\"ids\":[]}"));

        assertEquals(1, stickerIds().size());
    }

    private JsonNode scanRaw(String bits) throws IOException, InterruptedException {
        return expect(200, services.gatewayText("/api/v1/scans/raw", bits));
    }

    private List<String> bitRows() throws IOException {
        return new ArrayList<>(Files.readAllLines(services.stickerFile).stream()
                .filter(line -> line.matches("[01]{12}"))
                .toList());
    }
}
