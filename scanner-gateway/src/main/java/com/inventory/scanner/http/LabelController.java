package com.inventory.scanner.http;

import com.inventory.common.error.InvalidValueException;
import com.inventory.common.http.Access;
import com.inventory.common.http.Download;
import com.inventory.common.http.HttpModule;
import com.inventory.common.http.Request;
import com.inventory.common.http.Response;
import com.inventory.common.http.Router;
import com.inventory.scanner.label.LabelService;
import com.inventory.scanner.label.LabelSpec;

public final class LabelController implements HttpModule {

    private final LabelService labels;

    public LabelController(LabelService labels) {
        this.labels = labels;
    }

    @Override
    public void register(Router router) {
        // A label only spells out its ID, so any signed-in account may draw one.
        router.get("/api/v1/labels/{id}", Access.ACCOUNT, this::download);
    }

    private Response download(Request request) {
        LabelSpec spec = new LabelSpec(
                request.query("moduleMm").map(LabelController::decimal).orElse(LabelSpec.DEFAULT_MODULE_MM),
                request.query("caption").map(LabelController::flag).orElse(true));
        LabelService.Label label = labels.create(
                request.pathParam("id"), request.query("format").orElse("svg"), spec);
        return Response.download(label.fileName(), Download.of(label.contentType(), label.content()));
    }

    private static double decimal(String value) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw new InvalidValueException("moduleMm", "must be a number such as 0.5");
        }
    }

    private static boolean flag(String value) {
        if (value.equals("true") || value.equals("false")) {
            return Boolean.parseBoolean(value);
        }
        throw new InvalidValueException("caption", "must be true or false");
    }
}
