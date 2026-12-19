package com.inventory.api.label.gateway;

import com.inventory.api.label.LabelStore;
import com.inventory.api.label.LabelSyncReport;
import com.inventory.common.client.ServiceUnavailableException;
import java.util.List;

/** Used when the service is configured to run without a scanner gateway. */
public final class DisabledLabelStore implements LabelStore {

    @Override
    public void add(String id) {
    }

    @Override
    public void remove(String id) {
    }

    @Override
    public LabelSyncReport synchronise(List<String> ids) {
        throw new ServiceUnavailableException("scanner gateway", "label publishing is switched off", null);
    }
}
