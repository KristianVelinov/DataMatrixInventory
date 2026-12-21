package com.inventory.scanner.scan;

import com.inventory.common.auth.Credentials;
import com.inventory.common.client.ServiceClient;
import com.inventory.scanner.sticker.RecordDirectory;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Asks the Inventory API over HTTP, always on the caller's behalf: the inventory decides what
 * they may see.
 */
public final class HttpInventoryLookup implements InventoryLookup, RecordDirectory {

    record LabelList(List<String> ids) {
    }

    private final ServiceClient inventory;

    public HttpInventoryLookup(ServiceClient inventory) {
        this.inventory = inventory;
    }

    @Override
    public Optional<Object> find(Credentials caller, String id) {
        ServiceClient.Reply reply = inventory.with(caller.headers()).get("/api/v1/records/" + id);
        if (reply.status() == 404) {
            // A 404 for the route itself would also land here, so check it names the ID.
            if (!new String(reply.body(), StandardCharsets.UTF_8).contains(id)) {
                throw inventory.unexpected(reply);
            }
            return Optional.empty();
        }
        return Optional.of(inventory.expect(reply, Object.class));
    }

    @Override
    public Set<String> idsOf(Credentials caller) {
        ServiceClient.Reply reply = inventory.with(caller.headers()).get("/api/v1/labels");
        return Set.copyOf(inventory.expect(reply, LabelList.class).ids());
    }
}
