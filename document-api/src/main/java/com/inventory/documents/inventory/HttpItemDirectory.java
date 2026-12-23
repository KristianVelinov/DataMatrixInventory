package com.inventory.documents.inventory;

import com.inventory.common.auth.Credentials;
import com.inventory.common.client.ServiceClient;
import com.inventory.documents.application.ItemDirectory;
import com.inventory.documents.domain.ItemId;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/** Asks the inventory service, so this service never reads tables it does not own. */
public final class HttpItemDirectory implements ItemDirectory {

    private final ServiceClient inventory;

    public HttpItemDirectory(String inventoryUrl) {
        this.inventory = new ServiceClient("inventory service", inventoryUrl, Duration.ofSeconds(5));
    }

    @Override
    public boolean exists(Credentials caller, ItemId id) {
        // On the caller's behalf: the inventory answers only about their group.
        ServiceClient.Reply reply = inventory.with(caller.headers()).get("/api/v1/items/" + id.value());
        if (reply.status() == 200) {
            return true;
        }
        // A 404 about this item. Any other 404 means we are not talking to the inventory API.
        if (reply.status() == 404 && new String(reply.body(), StandardCharsets.UTF_8).contains(id.value())) {
            return false;
        }
        throw inventory.unexpected(reply);
    }
}
