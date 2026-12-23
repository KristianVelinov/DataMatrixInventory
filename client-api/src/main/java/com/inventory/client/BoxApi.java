package com.inventory.client;

import com.inventory.client.model.Archive;
import com.inventory.client.model.Box;
import com.inventory.client.model.BoxInput;
import com.inventory.client.model.BoxPage;
import com.inventory.client.model.ItemPage;
import java.util.Collections;

/** The boxes of the selected group. */
public final class BoxApi {

    private static final String BASE = "/api/v1/boxes";

    private final Transport inventory;

    BoxApi(Transport inventory) {
        this.inventory = inventory;
    }

    public BoxPage search(String text, int page, int size) {
        return inventory.get(Query.of(BASE).add("q", text).add("page", page).add("size", size).toString(),
                BoxPage.class);
    }

    public Box get(String id) {
        return inventory.get(path(id), Box.class);
    }

    public Box create(BoxInput input) {
        return inventory.post(BASE, input, Box.class);
    }

    /** Fails with a conflict if the box is no longer at {@code version}. */
    public Box update(String id, long version, BoxInput input) {
        return inventory.put(path(id), Transport.object(input).put("version", version), Box.class);
    }

    /** Moves the box with everything in it; a blank location means unknown. */
    public Box move(String id, String location) {
        return inventory.put(path(id) + "/location",
                Collections.singletonMap("location", location), Box.class);
    }

    /** Only an empty box can be deleted. */
    public void delete(String id) {
        inventory.delete(path(id));
    }

    public ItemPage contents(String id, Archive archive, int page, int size) {
        return inventory.get(Query.of(path(id) + "/items")
                .add("archive", ItemApi.name(archive))
                .add("page", page)
                .add("size", size)
                .toString(), ItemPage.class);
    }

    private static String path(String id) {
        return BASE + "/" + Query.segment(id);
    }
}
