package com.inventory.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.inventory.client.model.ScanResult;
import com.inventory.client.model.Sticker;
import java.util.List;
import java.util.Map;

/** The scanner gateway: scanning and the emulated sticker file. */
public final class ScannerApi {

    private static final String STICKERS = "/api/v1/stickers";

    private record StickerList(List<Sticker> stickers) {
    }

    private record Answer(
            Integer position,
            String id,
            int correctedCodewords,
            int rotation,
            ScanResult.Status status,
            JsonNode record) {

        ScanResult result() {
            return new ScanResult(position, id, correctedCodewords, rotation, status, Records.from(record));
        }
    }

    private final Transport gateway;

    ScannerApi(Transport gateway) {
        this.gateway = gateway;
    }

    /** Reads the sticker after the previous one. */
    public ScanResult scanNext() {
        return gateway.post("/api/v1/scans", null, Answer.class).result();
    }

    public ScanResult scanAt(int position) {
        return gateway.post("/api/v1/scans", Map.of("position", position), Answer.class).result();
    }

    /** Decodes bit data as a scanner would deliver it. */
    public ScanResult scanRaw(String bits) {
        return gateway.postText("/api/v1/scans/raw", bits, Answer.class).result();
    }

    public List<Sticker> stickers() {
        return gateway.get(STICKERS, StickerList.class).stickers();
    }

    /** Returns whether a sticker was added; none is if there already was one. */
    public boolean addSticker(String id) {
        return gateway.put(STICKERS + "/" + Query.segment(id), null, JsonNode.class).path("added").asBoolean();
    }

    public boolean removeSticker(String id) {
        return gateway.delete(STICKERS + "/" + Query.segment(id), JsonNode.class).path("removed").asBoolean();
    }
}
