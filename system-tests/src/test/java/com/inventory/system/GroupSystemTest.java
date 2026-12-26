package com.inventory.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.inventory.system.Services.Answer;
import com.inventory.system.Services.Session;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import org.junit.jupiter.api.Test;

class GroupSystemTest extends SystemTest {

    @Test
    void membersShareTheRecordsOfTheirGroup() throws Exception {
        Session owner = services.session();
        String box = createBox("Кутия");
        String item = createItem("Осцилоскоп", box);
        Session member = join(owner, "colleague");

        services.actAs(member);
        assertEquals(List.of(item), texts(expect(200, services.inventory("GET", "/api/v1/items", null))
                .get("items"), "id"));
        expect(200, services.inventory("PUT", "/api/v1/boxes/" + box + "/location", "{\"location\":\"Таван\"}"));
        String added = createItem("Сонда", box);
        assertEquals(List.of(box, item, added), stickerIds());

        services.actAs(owner);
        JsonNode seen = expect(200, services.inventory("GET", "/api/v1/boxes/" + box, null));
        assertEquals("Таван", seen.get("location").asText());
        assertEquals(2, seen.get("itemCount").asInt());
    }

    @Test
    void onlyOwnersSeeTheInviteCodeAndManage() throws Exception {
        Session owner = services.session();
        String path = "/api/v1/groups/" + owner.group();
        String code = expect(200, services.inventory("GET", path, null)).get("inviteCode").asText();
        assertTrue(code.matches("[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}"), code);

        services.actAs(services.signUp("colleague"));
        // Typed by hand: any case, no dashes.
        JsonNode joined = expect(200, joinWith(code.replace("-", " ").toLowerCase()));
        assertEquals("MEMBER", joined.get("role").asText());
        assertTrue(joined.get("inviteCode").isNull());
        assertEquals(List.of("owner", "colleague"), texts(joined.get("members"), "username"));
        assertEquals(2, expect(200, joinWith(code)).get("members").size(), "joining twice changes nothing");
        String ownerId = joined.get("members").get(0).get("userId").asText();

        expect(403, services.inventory("PUT", path, "{\"name\":\"Mine now\"}"));
        expect(403, services.inventory("POST", path + "/invite-code", null));
        expect(403, services.inventory("DELETE", path, null));
        expect(403, services.inventory("DELETE", path + "/members/" + ownerId, null));
        expect(403, services.inventory("PUT", path + "/members/" + ownerId, "{\"role\":\"MEMBER\"}"));

        services.actAs(owner);
        assertEquals("Лаборатория", expect(200, services.inventory("PUT", path,
                "{\"name\":\"Лаборатория\"}")).get("name").asText());
        String fresh = expect(200, services.inventory("POST", path + "/invite-code", null))
                .get("inviteCode").asText();
        assertNotEquals(code, fresh);
        services.actAs(services.signUp("latecomer"));
        expect(422, joinWith(code));
        expect(400, joinWith("nonsense"));
        expect(200, joinWith(fresh));
    }

    @Test
    void aGroupAlwaysKeepsAnOwner() throws Exception {
        Session owner = services.session();
        Session member = join(owner, "colleague");
        String path = "/api/v1/groups/" + owner.group();
        JsonNode members = expect(200, services.inventory("GET", path, null)).get("members");
        String ownerPath = path + "/members/" + members.get(0).get("userId").asText();
        String memberPath = path + "/members/" + members.get(1).get("userId").asText();

        expect(409, services.inventory("DELETE", ownerPath, null));
        expect(409, services.inventory("PUT", ownerPath, "{\"role\":\"MEMBER\"}"));
        expect(400, services.inventory("PUT", memberPath, "{\"role\":\"KING\"}"));
        expect(404, services.inventory("PUT", path + "/members/00000000-0000-0000-0000-000000000000",
                "{\"role\":\"MEMBER\"}"));

        expect(200, services.inventory("PUT", memberPath, "{\"role\":\"OWNER\"}"));
        expect(204, services.inventory("DELETE", ownerPath, null));

        // Having left, the former owner is an outsider.
        expect(404, services.inventory("GET", path, null));
        expect(403, services.inventory("GET", "/api/v1/items", null));
        services.actAs(member);
        assertEquals(1, expect(200, services.inventory("GET", path, null)).get("members").size());
    }

    @Test
    void twoOwnersCannotBothStepDown() throws Exception {
        Session owner = services.session();
        Session other = join(owner, "colleague");
        String path = "/api/v1/groups/" + owner.group();
        JsonNode members = expect(200, services.inventory("GET", path, null)).get("members");
        List<String> ids = texts(members, "userId");
        expect(200, services.inventory("PUT", path + "/members/" + ids.get(1), "{\"role\":\"OWNER\"}"));

        var turn = new java.util.concurrent.atomic.AtomicInteger();
        // Each leaves under their own session, at the same moment.
        List<Integer> statuses = concurrently(2, () -> {
            int n = turn.getAndIncrement();
            Session who = n == 0 ? owner : other;
            return services.inventoryAs(who, "DELETE", path + "/members/" + ids.get(n), null).status();
        });

        assertEquals(List.of(204, 409), statuses.stream().sorted().toList());
    }

    @Test
    void removedMembersLoseAccessEverywhereAtOnce() throws Exception {
        Session owner = services.session();
        Session member = join(owner, "colleague");
        String path = "/api/v1/groups/" + owner.group();
        String memberId = expect(200, services.inventory("GET", path, null))
                .get("members").get(1).get("userId").asText();

        expect(204, services.inventory("DELETE", path + "/members/" + memberId, null));

        services.actAs(member);
        expect(403, services.inventory("GET", "/api/v1/items", null));
        expect(403, services.documents("GET", "/api/v1/documents", null));
        expect(403, services.gateway("GET", "/api/v1/stickers", null));
    }

    @Test
    void onlyAnEmptyGroupCanBeDeleted() throws Exception {
        Session owner = services.session();
        String path = "/api/v1/groups/" + owner.group();
        String box = createBox("Кутия");
        expect(409, services.inventory("DELETE", path, null));
        expect(204, services.inventory("DELETE", "/api/v1/boxes/" + box, null));
        String document = expect(201, services.upload("fileName=a.txt&type=OTHER", "text/plain", new byte[] {1}))
                .get("id").asText();
        expect(409, services.inventory("DELETE", path, null));
        expect(204, services.documents("DELETE", "/api/v1/documents/" + document, null));

        expect(204, services.inventory("DELETE", path, null));

        expect(404, services.inventory("GET", path, null));
        assertEquals(0, expect(200, services.inventory("GET", "/api/v1/groups", null)).get("groups").size());
    }

    @Test
    void anotherGroupSeesAndChangesNothing() throws Exception {
        Session owner = services.session();
        String box = createBox("Кутия");
        String item = createItem("Таен предмет", box);
        String document = expect(201, services.upload(
                "fileName=secret.txt&type=OTHER&itemId=" + item, "text/plain", new byte[] {1}))
                .get("id").asText();
        Session outsider = services.signUpWithGroup("outsider");
        services.actAs(outsider);
        String own = createItem("Свой предмет", null);
        String ownDocument = expect(201, services.upload("fileName=own.txt&type=OTHER", "text/plain",
                new byte[] {2})).get("id").asText();

        assertEquals(List.of(own), texts(expect(200, services.inventory("GET", "/api/v1/items?archive=all", null))
                .get("items"), "id"));
        assertEquals(0, expect(200, services.inventory("GET", "/api/v1/boxes", null)).get("totalItems").asInt());
        for (String path : List.of("/api/v1/items/" + item, "/api/v1/boxes/" + box,
                "/api/v1/boxes/" + box + "/items", "/api/v1/records/" + item, "/api/v1/records/" + box)) {
            expect(404, services.inventory("GET", path, null));
        }
        expect(404, services.inventory("PUT", "/api/v1/items/" + item,
                "{\"version\":0,\"title\":\"x\",\"quantity\":1,\"purchase\":{\"price\":1}}"));
        expect(404, services.inventory("POST", "/api/v1/items/" + item + "/archive", null));
        expect(404, services.inventory("PUT", "/api/v1/boxes/" + box + "/location", "{\"location\":\"x\"}"));
        expect(404, services.inventory("DELETE", "/api/v1/boxes/" + box, null));
        expect(404, services.inventory("DELETE", "/api/v1/items/" + item, null));
        // Nor can their own record be put into someone else's box.
        expect(422, services.inventory("PUT", "/api/v1/items/" + own + "/placement",
                "{\"boxId\":\"" + box + "\"}"));
        assertEquals(List.of(own), texts(expect(200, services.inventory("GET", "/api/v1/labels", null))
                .get("ids"), null));

        assertEquals(List.of(ownDocument), texts(expect(200, services.documents("GET", "/api/v1/documents", null))
                .get("documents"), "id"));
        assertEquals(0, expect(200, services.documents("GET", "/api/v1/documents?itemId=" + item, null))
                .get("totalItems").asInt());
        String theirs = "/api/v1/documents/" + document;
        expect(404, services.documents("GET", theirs, null));
        expect(404, services.documents("GET", theirs + "/content", null));
        expect(404, services.documents("DELETE", theirs, null));
        expect(404, services.documents("PUT", theirs + "/items/" + own, null));
        expect(404, services.documents("DELETE", theirs + "/items/" + item, null));
        expect(422, services.documents("PUT", "/api/v1/documents/" + ownDocument + "/items/" + item, null));
        expect(422, services.upload("fileName=a.txt&type=OTHER&itemId=" + item, "text/plain", new byte[] {1}));

        assertEquals(List.of(own), stickerIds());
        expect(404, services.gateway("DELETE", "/api/v1/stickers/" + item, null));
        // Reading a sticker of theirs tells no more than the sticker itself.
        JsonNode scanned = expect(200, services.gateway("POST", "/api/v1/scans", "{\"position\":2}"));
        assertEquals(item, scanned.get("id").asText());
        assertEquals("UNKNOWN_ID", scanned.get("status").asText());
        assertTrue(scanned.get("record").isNull());
        JsonNode report = expect(200, services.inventory("POST", "/api/v1/labels/refresh", null));
        assertEquals(1, report.get("total").asInt());

        // Naming the other group does not help.
        services.actAs(outsider.in(owner.group()));
        expect(403, services.inventory("GET", "/api/v1/items/" + item, null));
        expect(403, services.documents("GET", theirs, null));
        expect(404, services.inventory("GET", "/api/v1/groups/" + owner.group(), null));

        services.actAs(owner);
        assertEquals(0, expect(200, services.inventory("GET", "/api/v1/items/" + item, null))
                .get("version").asInt());
        assertEquals(List.of(item), texts(expect(200, services.documents("GET", theirs, null))
                .get("itemIds"), null));
        assertEquals(List.of(box, item), stickerIds(), "a refresh by one group keeps the others' stickers");
    }

    @Test
    void theDatabaseItselfKeepsGroupsApart() throws Exception {
        Session owner = services.session();
        String box = createBox("Кутия");
        Session outsider = services.signUpWithGroup("outsider");
        services.actAs(outsider);
        String item = createItem("Свой предмет", null);

        assertThrows(SQLException.class,
                () -> execute("UPDATE items SET box_id = '" + box + "' WHERE id = '" + item + "'"));
        assertThrows(SQLException.class,
                () -> execute("UPDATE items SET group_id = '" + owner.group() + "' WHERE id = '" + item + "'"));
        assertThrows(SQLException.class,
                () -> execute("DELETE FROM account_groups WHERE id = '" + owner.group() + "'"));
    }

    @Test
    void recordsWithoutAnOwnerGoToTheNextAccount() throws Exception {
        // As left behind by the upgrade from the version without accounts.
        String box = createBox("Стара кутия");
        execute("DELETE FROM group_members");
        Session first = services.signUp("first");
        Session second = services.signUp("second");

        services.actAs(first);
        JsonNode groups = expect(200, services.inventory("GET", "/api/v1/groups", null)).get("groups");
        assertEquals(1, groups.size());
        assertEquals("OWNER", groups.get(0).get("role").asText());
        services.actAs(first.in(groups.get(0).get("id").asText()));
        expect(200, services.inventory("GET", "/api/v1/boxes/" + box, null));
        services.actAs(second);
        assertEquals(0, expect(200, services.inventory("GET", "/api/v1/groups", null)).get("groups").size());
    }

    /** A new account that has joined the group of {@code owner}. */
    private Session join(Session owner, String username) throws Exception {
        String code = expect(200, services.inventory("GET", "/api/v1/groups/" + owner.group(), null))
                .get("inviteCode").asText();
        Session account = services.signUp(username);
        services.actAs(account);
        expect(200, joinWith(code));
        services.actAs(owner);
        return account.in(owner.group());
    }

    private Answer joinWith(String code) throws Exception {
        return services.inventory("POST", "/api/v1/groups/join", "{\"inviteCode\":\"" + code + "\"}");
    }

    private static void execute(String statement) throws SQLException {
        try (Connection connection = DriverManager.getConnection(
                        System.getenv("INVENTORY_TEST_DB_URL"),
                        System.getenv().getOrDefault("INVENTORY_TEST_DB_USER", "inventory"),
                        System.getenv().getOrDefault("INVENTORY_TEST_DB_PASSWORD", "inventory"));
                Statement jdbc = connection.createStatement()) {
            jdbc.execute(statement);
        }
    }
}
