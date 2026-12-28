package com.inventory.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.inventory.client.FakeService.Reply;
import java.io.IOException;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The client against a real HTTP server on this machine. */
class TransportTest {

    record Greeting(String text) {
    }

    private static final String SERVICE_NAME = "test service";
    private static final int TRANSFER_SIZE = 200_000;

    private final Session session = new Session();
    private FakeService service;

    @AfterEach
    void stopService() {
        if (service != null) {
            service.close();
        }
    }

    private Transport against(Reply reply) throws IOException {
        service = new FakeService(reply);
        return new Transport(HttpClient.newHttpClient(), SERVICE_NAME, service.address(), session);
    }

    private ApiException refusalWithStatus(int status) throws IOException {
        try (FakeService refusing = new FakeService(Reply.empty(status))) {
            Transport transport = new Transport(HttpClient.newHttpClient(), SERVICE_NAME, refusing.address(), session);
            return assertThrows(ApiException.class, () -> transport.get("/anything", Greeting.class));
        }
    }

    @Test
    void readsTheJsonAnswer() throws IOException {
        Transport transport = against(Reply.json(200, "{\"text\":\"hello\"}"));

        assertEquals("hello", transport.get("/greeting", Greeting.class).text());
    }

    @Test
    void ignoresFieldsThisClientDoesNotKnow() throws IOException {
        Transport transport = against(Reply.json(200, "{\"text\":\"hello\",\"addedLater\":true}"));

        assertEquals("hello", transport.get("/greeting", Greeting.class).text());
    }

    @Test
    void sendsTheTokenAndTheGroupOfTheSession() throws IOException {
        UUID group = UUID.randomUUID();
        session.resume("secret-token");
        session.selectGroup(group);
        Transport transport = against(Reply.json(200, "{\"text\":\"x\"}"));

        transport.get("/greeting", Greeting.class);

        assertEquals("Bearer secret-token", service.header("Authorization"));
        assertEquals(group.toString(), service.header("X-Group-Id"));
    }

    @Test
    void sendsNoCredentialsWithoutASession() throws IOException {
        Transport transport = against(Reply.json(200, "{\"text\":\"x\"}"));

        transport.get("/greeting", Greeting.class);

        assertNull(service.header("Authorization"));
        assertNull(service.header("X-Group-Id"));
    }

    @Test
    void sendsABodyAsJson() throws IOException {
        Transport transport = against(Reply.json(200, "{\"text\":\"stored\"}"));

        transport.post("/greeting", new Greeting("hi"), Greeting.class);

        assertEquals("application/json", service.header("Content-Type"));
        assertEquals("{\"text\":\"hi\"}", new String(service.lastBody(), StandardCharsets.UTF_8));
    }

    @Test
    void usesTheExplanationAndFieldTheServerGivesForARefusal() throws IOException {
        Transport transport = against(Reply.json(422, "{\"detail\":\"Title is required\",\"field\":\"title\"}"));

        ApiException refusal = assertThrows(ApiException.class, () -> transport.get("/greeting", Greeting.class));

        assertEquals(422, refusal.status());
        assertEquals("Title is required", refusal.getMessage());
        assertEquals("title", refusal.field());
    }

    @Test
    void givesAGeneralMessageWhenTheRefusalIsNotJson() throws IOException {
        Transport transport = against(Reply.text(502, "<html>bad gateway</html>"));

        ApiException refusal = assertThrows(ApiException.class, () -> transport.get("/greeting", Greeting.class));

        assertEquals("The test service answered with status 502", refusal.getMessage());
        assertNull(refusal.field());
    }

    @Test
    void givesAGeneralMessageWhenTheRefusalHasNoBody() throws IOException {
        Transport transport = against(Reply.empty(404));

        ApiException refusal = assertThrows(ApiException.class, () -> transport.get("/greeting", Greeting.class));

        assertEquals("The test service answered with status 404", refusal.getMessage());
        assertTrue(refusal.isNotFound());
    }

    @Test
    void theStatusOfARefusalTellsWhatKindOfFailureItIs() throws IOException {
        assertTrue(refusalWithStatus(401).isSignedOut());
        assertTrue(refusalWithStatus(403).isForbidden());
        assertTrue(refusalWithStatus(409).isConflict());
        assertFalse(refusalWithStatus(409).isNotFound());
    }

    @Test
    void reportsAnAnswerItCannotReadAsAnApiException() throws IOException {
        Transport transport = against(Reply.json(200, "this is not json"));

        ApiException failure = assertThrows(ApiException.class, () -> transport.get("/greeting", Greeting.class));

        assertTrue(failure.getMessage().contains("cannot read"), failure.getMessage());
    }

    @Test
    void tellsTheUserWhenNothingListensAtTheAddress() throws IOException {
        FakeService gone = new FakeService(Reply.empty(200));
        String address = gone.address();
        gone.close();
        Transport transport = new Transport(HttpClient.newHttpClient(), SERVICE_NAME, address, session);

        ApiException failure = assertThrows(ApiException.class, () -> transport.get("/greeting", Greeting.class));

        assertEquals(0, failure.status());
        assertTrue(failure.getMessage().contains("Cannot connect to the test service at " + address),
                failure.getMessage());
    }

    @Test
    void downloadSavesTheFileAndReportsProgress(@TempDir Path folder) throws IOException {
        byte[] content = new byte[TRANSFER_SIZE];
        content[TRANSFER_SIZE - 1] = 42;
        Transport transport = against(Reply.bytes(200, content));
        Path target = folder.resolve("saved.bin");
        LastProgress progress = new LastProgress();

        transport.download("/file", target, progress);

        assertArrayEquals(content, Files.readAllBytes(target));
        assertEquals(TRANSFER_SIZE, progress.done.get());
        assertEquals(TRANSFER_SIZE, progress.total.get());
    }

    @Test
    void aRefusedDownloadLeavesTheExistingFileAndNoLeftoversBehind(@TempDir Path folder) throws IOException {
        Path target = folder.resolve("saved.bin");
        Files.writeString(target, "old content");
        Transport transport = against(Reply.json(404, "{\"detail\":\"No such document\"}"));

        ApiException refusal =
                assertThrows(ApiException.class, () -> transport.download("/file", target, Progress.NONE));

        assertEquals("No such document", refusal.getMessage());
        assertEquals("old content", Files.readString(target));
        try (Stream<Path> files = Files.list(folder)) {
            assertEquals(List.of(target), files.toList());
        }
    }

    @Test
    void uploadSendsTheWholeFileAndReportsProgressUpToItsSize(@TempDir Path folder) throws IOException {
        Path file = Files.write(folder.resolve("manual.pdf"), new byte[TRANSFER_SIZE]);
        Transport transport = against(Reply.json(200, "{\"text\":\"stored\"}"));
        LastProgress progress = new LastProgress();

        Greeting answer = transport.postFile("/upload", file, "application/pdf", progress, Greeting.class);

        assertEquals("stored", answer.text());
        assertEquals("application/pdf", service.header("Content-Type"));
        assertEquals(TRANSFER_SIZE, service.lastBody().length);
        assertEquals(TRANSFER_SIZE, progress.done.get());
        assertEquals(TRANSFER_SIZE, progress.total.get());
    }

    /** Keeps the last report; the client calls it from its own threads. */
    private static final class LastProgress implements Progress {

        final AtomicLong done = new AtomicLong(-1);
        final AtomicLong total = new AtomicLong(-2);

        @Override
        public void update(long doneSoFar, long expected) {
            done.set(doneSoFar);
            total.set(expected);
        }
    }
}
