package com.inventory.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.inventory.system.Services.Answer;
import com.inventory.system.Services.Session;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import org.junit.jupiter.api.Test;

class AccountSystemTest extends SystemTest {

    @Test
    void signsUpAndIsSignedInAtOnce() throws Exception {
        services.actAs(Session.NOBODY);

        JsonNode created = expect(201, services.inventory("POST", "/api/v1/auth/signup",
                "{\"username\":\" Ivan.Petrov \",\"displayName\":\"Иван\",\"password\":\"много тайна\"}"));

        assertEquals("ivan.petrov", created.get("user").get("username").asText());
        assertEquals("Иван", created.get("user").get("displayName").asText());
        assertEquals(0, created.get("groups").size());
        services.actAs(new Session(created.get("token").asText(), null));
        JsonNode session = expect(200, services.inventory("GET", "/api/v1/auth/session", null));
        assertFalse(session.has("token"), "the token is only shown when it is made");
        assertFalse(session.toString().contains("pbkdf2"));
        // Only digests are stored.
        assertTrue(stored("SELECT password_hash FROM users WHERE username = 'ivan.petrov'")
                .startsWith("pbkdf2-sha256$600000$"));
        assertEquals("0", stored("SELECT count(*) FROM sessions WHERE token_hash = convert_to('"
                + created.get("token").asText() + "', 'UTF8')"));
    }

    @Test
    void refusesBadOrTakenNamesAndWeakPasswords() throws Exception {
        services.actAs(Session.NOBODY);

        assertEquals("username", expect(400, signUp("a b", "long-enough")).get("field").asText());
        assertEquals("password", expect(400, signUp("newcomer", "short")).get("field").asText());
        assertEquals("password", expect(400, signUp("newcomer", "NEWCOMER")).get("field").asText());
        expect(400, services.inventory("POST", "/api/v1/auth/signup", "{}"));
        expect(409, signUp("OWNER", "long-enough"));

        assertEquals("1", stored("SELECT count(*) FROM users"));
    }

    @Test
    void onlyOneOfManySimultaneousSignUpsGetsAName() throws Exception {
        services.actAs(Session.NOBODY);

        var statuses = concurrently(8, () -> signUp("popular", "long-enough").status());

        assertEquals(1, statuses.stream().filter(status -> status == 201).count(), statuses.toString());
        assertEquals(7, statuses.stream().filter(status -> status == 409).count(), statuses.toString());
    }

    @Test
    void signsInAndOut() throws Exception {
        services.actAs(Session.NOBODY);

        Answer wrong = signIn("owner", "not-the-password");
        Answer unknown = signIn("nobody", "not-the-password");
        assertEquals(401, wrong.status(), wrong.text());
        assertEquals("Bearer", wrong.header("WWW-Authenticate"));
        // The answers do not tell which names exist.
        assertEquals(wrong.text(), unknown.text());
        expect(400, services.inventory("POST", "/api/v1/auth/login", "{\"username\":\"owner\"}"));

        JsonNode signedIn = expect(200, signIn("Owner", Services.PASSWORD));
        assertEquals("OWNER", signedIn.get("groups").get(0).get("role").asText());
        services.actAs(new Session(signedIn.get("token").asText(), signedIn.get("groups").get(0).get("id").asText()));
        expect(200, services.inventory("GET", "/api/v1/items", null));

        expect(204, services.inventory("POST", "/api/v1/auth/logout", null));

        expect(401, services.inventory("GET", "/api/v1/items", null));
        expect(401, services.documents("GET", "/api/v1/documents", null));
        expect(401, services.gateway("GET", "/api/v1/stickers", null));
    }

    @Test
    void slowsDownPasswordGuessing() throws Exception {
        services.actAs(Session.NOBODY);
        for (int i = 0; i < 10; i++) {
            expect(401, signIn("owner", "guess-number-" + i));
        }

        expect(429, signIn("owner", "guess-number-11"));
        // Even the right password has to wait, so the answer gives nothing away.
        expect(429, signIn("owner", Services.PASSWORD));
    }

    @Test
    void everythingButSigningInNeedsASession() throws Exception {
        String item = createItem("Нещо", null);
        Session owner = services.session();
        for (Session stranger : new Session[] {
                Session.NOBODY.in(owner.group()),
                new Session("x".repeat(43), owner.group()),
                new Session("not a token", owner.group())}) {
            services.actAs(stranger);
            expect(401, services.inventory("GET", "/api/v1/items/" + item, null));
            expect(401, services.inventory("POST", "/api/v1/boxes", "{\"name\":\"x\"}"));
            expect(401, services.inventory("POST", "/api/v1/labels/refresh", null));
            expect(401, services.inventory("GET", "/api/v1/groups", null));
            expect(401, services.documents("GET", "/api/v1/documents", null));
            expect(401, services.upload("fileName=a.txt&type=OTHER", "text/plain", new byte[] {1}));
            expect(401, services.gateway("POST", "/api/v1/scans", null));
            expect(401, services.gateway("GET", "/api/v1/labels/" + item, null));
        }
        services.actAs(Session.NOBODY);
        expect(200, services.inventory("GET", "/health", null));
        expect(200, services.gateway("GET", "/health", null));
        expect(200, services.documents("GET", "/health", null));
        assertFalse(containsFile(services.documentDirectory));
    }

    @Test
    void recordRequestsMustNameAGroupOfTheCaller() throws Exception {
        Session owner = services.session();

        services.actAs(owner.in(null));
        expect(400, services.inventory("GET", "/api/v1/items", null));
        expect(400, services.documents("GET", "/api/v1/documents", null));
        services.actAs(owner.in("nonsense"));
        expect(400, services.inventory("GET", "/api/v1/items", null));
        services.actAs(owner.in("00000000-0000-0000-0000-000000000000"));
        expect(403, services.inventory("GET", "/api/v1/items", null));
        expect(403, services.documents("GET", "/api/v1/documents", null));
        expect(403, services.gateway("GET", "/api/v1/stickers", null));
    }

    @Test
    void changesNameAndPassword() throws Exception {
        Session here = services.session();
        services.actAs(Session.NOBODY);
        Session elsewhere = new Session(
                expect(200, signIn("owner", Services.PASSWORD)).get("token").asText(), null);
        services.actAs(here);

        assertEquals("Собственик", expect(200, services.inventory("PUT", "/api/v1/account",
                "{\"displayName\":\"Собственик\"}")).get("user").get("displayName").asText());
        expect(400, services.inventory("PUT", "/api/v1/account", "{\"displayName\":\" \"}"));
        assertEquals("currentPassword", expect(400, changePassword("wrong-password", "another-password"))
                .get("field").asText());
        assertEquals("newPassword", expect(400, changePassword(Services.PASSWORD, "short"))
                .get("field").asText());

        expect(204, changePassword(Services.PASSWORD, "another-password"));

        expect(200, services.inventory("GET", "/api/v1/auth/session", null));
        services.actAs(elsewhere);
        expect(401, services.inventory("GET", "/api/v1/auth/session", null));
        services.actAs(Session.NOBODY);
        expect(401, signIn("owner", Services.PASSWORD));
        expect(200, signIn("owner", "another-password"));
    }

    @Test
    void sessionsExpire() throws Exception {
        execute("UPDATE sessions SET expires_at = now() - interval '1 second'");

        expect(401, services.inventory("GET", "/api/v1/auth/session", null));
    }

    private Answer signUp(String username, String password) throws Exception {
        return services.inventory("POST", "/api/v1/auth/signup",
                "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
    }

    private Answer signIn(String username, String password) throws Exception {
        return services.inventory("POST", "/api/v1/auth/login",
                "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
    }

    private Answer changePassword(String current, String replacement) throws Exception {
        return services.inventory("PUT", "/api/v1/account/password",
                "{\"currentPassword\":\"" + current + "\",\"newPassword\":\"" + replacement + "\"}");
    }

    private static String stored(String query) throws Exception {
        try (Connection connection = connect();
                Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery(query)) {
            assertTrue(rows.next());
            return rows.getString(1);
        }
    }

    private static void execute(String update) throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute(update);
        }
    }

    private static Connection connect() throws Exception {
        return DriverManager.getConnection(
                System.getenv("INVENTORY_TEST_DB_URL"),
                System.getenv().getOrDefault("INVENTORY_TEST_DB_USER", "inventory"),
                System.getenv().getOrDefault("INVENTORY_TEST_DB_PASSWORD", "inventory"));
    }
}
