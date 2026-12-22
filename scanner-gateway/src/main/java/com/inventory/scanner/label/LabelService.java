package com.inventory.scanner.label;

import com.inventory.common.error.InvalidValueException;
import com.inventory.scanner.datamatrix.DataMatrixEncoder;
import com.inventory.scanner.sticker.LabelIds;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Generates printable labels for any well-formed ID. Creating a label creates no inventory
 * record.
 */
public final class LabelService {

    /** A finished file. */
    public record Label(String fileName, String contentType, byte[] content) {
    }

    private final DataMatrixEncoder encoder;
    private final Map<String, LabelRenderer> renderers = new LinkedHashMap<>();

    public LabelService(DataMatrixEncoder encoder, List<LabelRenderer> available) {
        this.encoder = encoder;
        available.forEach(renderer -> renderers.put(renderer.format(), renderer));
    }

    public Label create(String id, String format, LabelSpec spec) {
        LabelIds.require(id);
        LabelRenderer renderer = renderers.get(format.toLowerCase(Locale.ROOT));
        if (renderer == null) {
            throw new InvalidValueException("format", "must be one of " + String.join(", ", renderers.keySet()));
        }
        return new Label(
                id + "." + renderer.format(),
                renderer.contentType(),
                renderer.render(encoder.encode(id), id, spec));
    }
}
