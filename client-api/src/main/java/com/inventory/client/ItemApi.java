package com.inventory.client;

import com.inventory.client.model.Archive;
import com.inventory.client.model.Item;
import com.inventory.client.model.ItemInput;
import com.inventory.client.model.ItemPage;
import com.inventory.client.model.ItemQuery;
import com.inventory.client.model.Placement;
import java.util.Locale;

/** The items of the selected group. */
public final class ItemApi {

    private static final String BASE = "/api/v1/items";

    private final Transport inventory;

    ItemApi(Transport inventory) {
        this.inventory = inventory;
    }

    public ItemPage search(ItemQuery query) {
        return inventory.get(Query.of(BASE)
                .add("q", query.text())
                .add("category", query.category())
                .add("manufacturer", query.manufacturer())
                .add("boxId", query.boxId())
                .add("archive", name(query.archive()))
                .add("page", query.page())
                .add("size", query.size())
                .toString(), ItemPage.class);
    }

    public Item get(String id) {
        return inventory.get(path(id), Item.class);
    }

    public Item create(ItemInput input) {
        return inventory.post(BASE, input, Item.class);
    }

    /** Fails with a conflict if the item is no longer at {@code version}. */
    public Item update(String id, long version, ItemInput input) {
        return inventory.put(path(id), Transport.object(input).put("version", version), Item.class);
    }

    public Item move(String id, Placement placement) {
        return inventory.put(path(id) + "/placement", placement, Item.class);
    }

    public Item archive(String id) {
        return inventory.post(path(id) + "/archive", null, Item.class);
    }

    public Item restore(String id) {
        return inventory.post(path(id) + "/restore", null, Item.class);
    }

    /** Removes the item for good; archive it to keep the record. */
    public void delete(String id) {
        inventory.delete(path(id));
    }

    static String name(Archive archive) {
        return archive == null ? null : archive.name().toLowerCase(Locale.ROOT);
    }

    private static String path(String id) {
        return BASE + "/" + Query.segment(id);
    }
}
