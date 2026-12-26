package com.inventory.system;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.inventory.client.ApiException;
import com.inventory.client.InventoryClient;
import com.inventory.client.ServerAddresses;
import com.inventory.client.model.Archive;
import com.inventory.client.model.Box;
import com.inventory.client.model.BoxInput;
import com.inventory.client.model.Document;
import com.inventory.client.model.DocumentQuery;
import com.inventory.client.model.DocumentType;
import com.inventory.client.model.FileUpload;
import com.inventory.client.model.FoundRecord;
import com.inventory.client.model.Group;
import com.inventory.client.model.Item;
import com.inventory.client.model.ItemInput;
import com.inventory.client.model.ItemQuery;
import com.inventory.client.model.LabelFormat;
import com.inventory.client.model.LinkInput;
import com.inventory.client.model.Member;
import com.inventory.client.model.Placement;
import com.inventory.client.model.Purchase;
import com.inventory.client.model.RefreshReport;
import com.inventory.client.model.ScanResult;
import com.inventory.client.model.ServiceStatus;
import com.inventory.client.model.SessionInfo;
import com.inventory.client.model.Sticker;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The client library against the real services: every operation the desktop program offers. */
class ClientSystemTest extends SystemTest {

    private InventoryClient client;

    @BeforeEach
    void signIn() {
        client = new InventoryClient(services.addresses());
        client.auth().signUp("desktop", "Настолен потребител", "desktop-password");
    }

    @AfterEach
    void closeClient() {
        if (client != null) {
            client.close();
        }
    }

    @Test
    void accountsAndGroups() {
        SessionInfo session = client.auth().current();
        assertEquals("Настолен потребител", session.user().displayName());
        assertTrue(session.groups().isEmpty());
        assertEquals("Ново име", client.auth().rename("Ново име").user().displayName());
        client.auth().changePassword("desktop-password", "changed-password");

        Group group = client.groups().create("Лаборатория");
        assertEquals("OWNER", group.role());
        assertEquals(List.of("Лаборатория"),
                client.groups().mine().stream().map(g -> g.name()).toList());
        assertEquals("Lab", client.groups().rename(group.id(), "Lab").name());
        String code = client.groups().newInviteCode(group.id()).inviteCode();
        assertNotNull(code);
        assertNotNull(client.groups().get(group.id()).members().get(0).joinedAt());

        try (InventoryClient other = new InventoryClient(services.addresses())) {
            other.auth().signUp("friend", "", "friend-password");
            assertNull(other.groups().join(code).inviteCode());
            Member friend = client.groups().get(group.id()).members().get(1);
            assertEquals("OWNER", client.groups().changeRole(group.id(), friend.userId(), "OWNER")
                    .members().stream().filter(m -> m.userId().equals(friend.userId())).findFirst()
                    .orElseThrow().role());
            client.groups().removeMember(group.id(), friend.userId());
            assertTrue(other.groups().mine().isEmpty());
        }
        client.groups().delete(group.id());

        client.auth().signOut();
        assertFalse(client.session().isSignedIn());
        ApiException wrong = assertThrows(ApiException.class,
                () -> client.auth().signIn("desktop", "desktop-password"));
        assertTrue(wrong.isSignedOut());
        assertEquals("Wrong username or password", wrong.getMessage());
        assertEquals("desktop", client.auth().signIn("desktop", "changed-password").user().username());
    }

    @Test
    void itemsBoxesLabelsAndScans() throws Exception {
        client.session().selectGroup(client.groups().create("Lab").id());

        Box box = client.boxes().create(new BoxInput("Кабели & адаптери", null, "Мазе"));
        box = client.boxes().update(box.id(), box.version(), new BoxInput("Кабели", "USB", "Мазе"));
        assertEquals("Таван", client.boxes().move(box.id(), "Таван").location());
        assertNull(client.boxes().move(box.id(), "").location());
        assertEquals(1, client.boxes().search("кабел", 0, 10).totalItems());

        ItemInput input = new ItemInput("Осцилоскоп 100% + #1", "d", "Уреди", "Rigol", 2, "n",
                new Purchase(LocalDate.of(2026, 3, 14), new BigDecimal("699.90"), "Shop",
                        "https://shop.example/?a=1&b=2"),
                Placement.at("Бюро"));
        Item item = client.items().create(input);
        assertEquals(new BigDecimal("699.90"), item.purchase().price());
        assertEquals(LocalDate.of(2026, 3, 14), item.purchase().date());
        assertEquals(item, client.items().get(item.id()));
        Item updated = client.items().update(item.id(), item.version(), input);
        assertEquals(item.version(), updated.version());
        Item moved = client.items().move(item.id(), Placement.inBox(box.id()));
        assertEquals(box.id(), moved.placement().boxId());
        ApiException stale = assertThrows(ApiException.class,
                () -> client.items().update(item.id(), item.version(), input));
        assertTrue(stale.isConflict());
        ApiException invalid = assertThrows(ApiException.class, () -> client.items().create(
                new ItemInput("x", null, null, null, 0, null, new Purchase(null, BigDecimal.ONE, null, null),
                        null)));
        assertEquals("quantity", invalid.field());

        assertEquals(1, client.items().search(new ItemQuery(
                "100% + #1", "уреди", "rigol", box.id(), Archive.ACTIVE, 0, 10)).totalItems());
        assertEquals(1, client.boxes().contents(box.id(), Archive.ACTIVE, 0, 10).totalItems());
        assertTrue(client.items().archive(item.id()).archived());
        assertEquals(1, client.items().search(new ItemQuery(
                null, null, null, null, Archive.ARCHIVED, 0, 10)).totalItems());
        assertFalse(client.items().restore(item.id()).archived());

        FoundRecord found = client.records().find(item.id());
        assertEquals("item", found.type());
        assertEquals(item.id(), found.item().id());
        assertEquals(box.id(), client.records().find(box.id()).box().id());
        assertEquals(404, assertThrows(ApiException.class, () -> client.records().find("A9999999")).status());
        assertEquals(400, assertThrows(ApiException.class, () -> client.records().find("..")).status());

        assertEquals(2, client.labels().ids().size());
        List<Sticker> stickers = client.scanner().stickers();
        assertEquals(List.of(box.id(), item.id()), stickers.stream().map(Sticker::id).toList());
        assertTrue(client.scanner().removeSticker(item.id()));
        assertFalse(client.scanner().removeSticker(item.id()));
        assertTrue(client.scanner().addSticker(item.id()));
        assertTrue(client.scanner().removeSticker(item.id()));
        RefreshReport report = client.labels().refresh();
        assertEquals(List.of(item.id()), report.added());

        ScanResult next = client.scanner().scanNext();
        assertEquals(ScanResult.Status.FOUND, next.status());
        assertEquals(box.id(), next.record().box().id());
        assertEquals(item.id(), client.scanner().scanAt(2).record().item().id());
        String bits = String.join("\n", Files.readAllLines(services.stickerFile).stream()
                .filter(line -> line.matches("[01]{12}")).limit(12).toList());
        assertEquals(box.id(), client.scanner().scanRaw(bits).id());
        assertEquals(422, assertThrows(ApiException.class, () -> client.scanner().scanRaw("01")).status());

        for (LabelFormat format : LabelFormat.values()) {
            assertTrue(client.labels().render(item.id(), format, 0.75, false).length > 50);
        }

        client.items().delete(item.id());
        assertTrue(assertThrows(ApiException.class, () -> client.items().get(item.id())).isNotFound());
        assertTrue(assertThrows(ApiException.class, () -> client.items().delete(item.id())).isNotFound());
        assertEquals(List.of(box.id()), client.scanner().stickers().stream().map(Sticker::id).toList());
        client.boxes().delete(box.id());
        assertEquals(0, client.boxes().search(null, 0, 10).totalItems());
    }

    @Test
    void documents() throws Exception {
        client.session().selectGroup(client.groups().create("Lab").id());
        Item item = client.items().create(new ItemInput("Нещо", null, null, null, 1, null,
                new Purchase(null, BigDecimal.ONE, null, null), null));
        byte[] content = new byte[600_000];
        new Random(5).nextBytes(content);
        String name = localFileName();
        Path source = Files.write(directory.resolve(name), content);
        AtomicLong sent = new AtomicLong();

        Document file = client.documents().upload(
                new FileUpload(source, DocumentType.MANUAL, null, item.id()), (done, total) -> sent.set(done));

        assertEquals(content.length, sent.get());
        assertEquals(name, file.fileName());
        assertEquals(List.of(item.id()), file.itemIds());
        Path copy = directory.resolve("copy.bin");
        AtomicLong received = new AtomicLong();
        client.documents().download(file.id(), copy, (done, total) -> received.set(done));
        assertArrayEquals(content, Files.readAllBytes(copy));
        assertEquals(content.length, received.get());

        Document link = client.documents().addLink(new LinkInput(
                "https://example.com/a", DocumentType.SPECIFICATION, "Datasheet", List.of()));
        link = client.documents().update(link.id(), link.version(), DocumentType.OTHER, "Страница",
                "https://example.com/b");
        assertEquals("https://example.com/b", link.url());
        assertEquals("Ново", client.documents()
                .update(file.id(), file.version(), DocumentType.RECEIPT, "Ново", null).title());
        assertEquals(List.of(item.id()), client.documents().attach(link.id(), item.id()).itemIds());
        assertEquals(2, client.documents().search(new DocumentQuery(null, null, item.id(), 0, 10))
                .totalItems());
        assertTrue(client.documents().detach(link.id(), item.id()).itemIds().isEmpty());
        assertEquals(1, client.documents().search(new DocumentQuery("страница", DocumentType.OTHER, null, 0, 10))
                .totalItems());
        assertEquals("Страница", client.documents().get(link.id()).title());

        // A refused download leaves an existing file alone.
        String linkId = link.id();
        Files.writeString(copy, "keep me", StandardCharsets.UTF_8);
        assertEquals(409, assertThrows(ApiException.class,
                () -> client.documents().download(linkId, copy, (done, total) -> { })).status());
        assertEquals("keep me", Files.readString(copy));
        try (var files = Files.list(directory)) {
            assertTrue(files.noneMatch(path -> path.toString().endsWith(".part")));
        }
        // A refused upload says why.
        Path large = Files.write(directory.resolve("large.bin"),
                new byte[Services.MAX_FILE_MB * 1024 * 1024 + 1]);
        assertEquals(413, assertThrows(ApiException.class, () -> client.documents()
                .upload(new FileUpload(large, DocumentType.OTHER, null, null), (done, total) -> { })).status());

        client.documents().delete(file.id());
        client.documents().delete(link.id());
        assertEquals(0, client.documents().search(new DocumentQuery(null, null, null, 0, 10)).totalItems());
    }

    @Test
    void reportsWhichServicesAreUp() {
        assertTrue(client.health().stream().allMatch(ServiceStatus::up));
        services.stopGateway();

        List<ServiceStatus> status = client.health();

        assertEquals(List.of(true, false, true), status.stream().map(ServiceStatus::up).toList());
        assertNotNull(status.get(1).problem());
        assertEquals(0, assertThrows(ApiException.class, () -> client.scanner().scanNext()).status());
        assertThrows(IllegalArgumentException.class, () -> new ServerAddresses("::", "x", "y"));
    }

    /**
     * A Cyrillic name with characters that need escaping in a request. A Java process on Linux
     * without a UTF-8 locale cannot create such a file at all; it gets a plain name instead.
     */
    private static String localFileName() {
        String name = "Ръководство + бележки.bin";
        Charset files = Charset.forName(System.getProperty("sun.jnu.encoding", "UTF-8"));
        return files.newEncoder().canEncode(name) ? name : "manual + notes.bin";
    }
}
