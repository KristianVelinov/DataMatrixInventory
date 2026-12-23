package com.inventory.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.inventory.client.model.ServiceStatus;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;

/**
 * Entry point of the client library: one signed-in user talking to the services over HTTP.
 * Methods block until the answer arrives, so a user interface must call them off its own
 * thread. Failures are reported as {@link ApiException}.
 */
public final class InventoryClient implements AutoCloseable {

    private final ServerAddresses addresses;
    private final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final Session session = new Session();
    private final Transport inventory;
    private final Transport gateway;
    private final Transport documentService;

    private final AuthApi auth;
    private final GroupApi groups;
    private final ItemApi items;
    private final BoxApi boxes;
    private final RecordApi records;
    private final LabelApi labels;
    private final ScannerApi scanner;
    private final DocumentApi documents;

    public InventoryClient(ServerAddresses addresses) {
        this.addresses = addresses;
        this.inventory = new Transport(http, "inventory service", addresses.inventory(), session);
        this.gateway = new Transport(http, "scanner gateway", addresses.scanner(), session);
        this.documentService = new Transport(http, "document service", addresses.documents(), session);
        this.auth = new AuthApi(inventory, session);
        this.groups = new GroupApi(inventory);
        this.items = new ItemApi(inventory);
        this.boxes = new BoxApi(inventory);
        this.records = new RecordApi(inventory);
        this.labels = new LabelApi(inventory, gateway);
        this.scanner = new ScannerApi(gateway);
        this.documents = new DocumentApi(documentService);
    }

    public ServerAddresses addresses() {
        return addresses;
    }

    public Session session() {
        return session;
    }

    public AuthApi auth() {
        return auth;
    }

    public GroupApi groups() {
        return groups;
    }

    public ItemApi items() {
        return items;
    }

    public BoxApi boxes() {
        return boxes;
    }

    public RecordApi records() {
        return records;
    }

    public LabelApi labels() {
        return labels;
    }

    public ScannerApi scanner() {
        return scanner;
    }

    public DocumentApi documents() {
        return documents;
    }

    /** Asks each service whether it is healthy. */
    public List<ServiceStatus> health() {
        return List.of(health(inventory), health(gateway), health(documentService));
    }

    private static ServiceStatus health(Transport service) {
        try {
            JsonNode answer = service.get("/health", JsonNode.class);
            boolean up = answer.path("status").asText().equals("UP");
            return new ServiceStatus(service.name(), service.address(), up,
                    up ? null : "It did not report that it is up");
        } catch (ApiException e) {
            return new ServiceStatus(service.name(), service.address(), false, e.getMessage());
        }
    }

    /** Abandons requests still running. */
    @Override
    public void close() {
        http.shutdownNow();
    }
}
