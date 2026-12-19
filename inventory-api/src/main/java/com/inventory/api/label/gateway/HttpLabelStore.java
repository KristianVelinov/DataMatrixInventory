package com.inventory.api.label.gateway;

import com.inventory.api.label.LabelStore;
import com.inventory.api.label.LabelSyncReport;
import com.inventory.common.auth.AuthHeaders;
import com.inventory.common.client.ServiceClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/** The labels held by the scanner gateway. */
public final class HttpLabelStore implements LabelStore {

    private static final String SERVICE = "scanner gateway";
    /** Reserved for services: it reaches the labels of every group. */
    private static final String PATH = "/internal/v1/stickers";

    private final ServiceClient single;
    private final ServiceClient bulk;

    public HttpLabelStore(String gatewayUrl, String serviceKey) {
        Map<String, String> credentials = Map.of(AuthHeaders.SERVICE_KEY, serviceKey);
        // A single label must not hold up creating an item; a full refresh may take longer.
        this.single = new ServiceClient(SERVICE, gatewayUrl, Duration.ofSeconds(3)).with(credentials);
        this.bulk = new ServiceClient(SERVICE, gatewayUrl, Duration.ofMinutes(2)).with(credentials);
    }

    @Override
    public void add(String id) {
        single.requireSuccess(single.put(PATH + "/" + id));
    }

    @Override
    public void remove(String id) {
        single.requireSuccess(single.delete(PATH + "/" + id));
    }

    @Override
    public LabelSyncReport synchronise(List<String> ids) {
        return bulk.expect(bulk.put(PATH, Map.of("ids", ids)), LabelSyncReport.class);
    }
}
