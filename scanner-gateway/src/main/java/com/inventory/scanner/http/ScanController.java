package com.inventory.scanner.http;

import com.inventory.common.http.Access;
import com.inventory.common.http.HttpModule;
import com.inventory.common.http.Request;
import com.inventory.common.http.Response;
import com.inventory.common.http.Router;
import com.inventory.scanner.scan.EmulatedScanner;
import com.inventory.scanner.scan.ScanService;
import com.inventory.scanner.scan.ScanSource;
import java.io.IOException;

public final class ScanController implements HttpModule {

    /** @param position which sticker of the file to scan; the next one if omitted */
    record ScanRequest(Integer position) {
    }

    private final ScanService scans;
    private final EmulatedScanner scanner;

    public ScanController(ScanService scans, EmulatedScanner scanner) {
        this.scans = scans;
        this.scanner = scanner;
    }

    @Override
    public void register(Router router) {
        // Scanning changes nothing, so members who may only view can scan too.
        // "Pull the trigger" on the emulated scanner.
        router.post("/api/v1/scans", Access.GROUP_READ, this::scan)
                // Raw data sent by the caller, as real hardware would deliver it.
                .post("/api/v1/scans/raw", Access.GROUP_READ, request -> Response.ok(scans.process(
                        request.caller().credentials(), new ScanSource.Scan(null, request.textBody()))));
    }

    private Response scan(Request request) throws IOException {
        Integer position = request.optionalBody(ScanRequest.class).map(ScanRequest::position).orElse(null);
        ScanSource.Scan scan = position == null ? scanner.next() : scanner.at(position);
        return Response.ok(scans.process(request.caller().credentials(), scan));
    }
}
