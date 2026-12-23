package com.inventory.client;

import com.inventory.client.model.LabelFormat;
import com.inventory.client.model.RefreshReport;
import java.util.List;

/** Printable labels and the upkeep of the sticker file. */
public final class LabelApi {

    private record Ids(List<String> ids) {
    }

    private final Transport inventory;
    private final Transport gateway;

    LabelApi(Transport inventory, Transport gateway) {
        this.inventory = inventory;
        this.gateway = gateway;
    }

    /** Every ID of the group that should have a label. */
    public List<String> ids() {
        return inventory.get("/api/v1/labels", Ids.class).ids();
    }

    /** Creates missing stickers and removes those of records that no longer exist. */
    public RefreshReport refresh() {
        return inventory.postSlowly("/api/v1/labels/refresh", RefreshReport.class);
    }

    /**
     * A finished label file.
     *
     * @param moduleMm printed width of one square of the symbol, in millimetres
     * @param caption  whether to print the ID under the symbol
     */
    public byte[] render(String id, LabelFormat format, double moduleMm, boolean caption) {
        return gateway.getBytes(Query.of("/api/v1/labels/" + Query.segment(id))
                .add("format", format.extension())
                .add("moduleMm", moduleMm)
                .add("caption", caption)
                .toString());
    }
}
