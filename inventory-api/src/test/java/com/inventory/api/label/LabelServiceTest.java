package com.inventory.api.label;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.inventory.common.auth.GroupId;
import com.inventory.common.client.ServiceUnavailableException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LabelServiceTest {

    private final List<String> calls = new ArrayList<>();
    private boolean down;

    private final LabelService service = new LabelService(new LabelStore() {
        @Override
        public void add(String id) {
            record("add " + id);
        }

        @Override
        public void remove(String id) {
            record("remove " + id);
        }

        @Override
        public LabelSyncReport synchronise(List<String> ids) {
            record("synchronise " + ids);
            return new LabelSyncReport(ids.size(), ids, List.of("A0000099"), 0, 0);
        }

        private void record(String call) {
            if (down) {
                throw new ServiceUnavailableException("scanner gateway", "down", null);
            }
            calls.add(call);
        }
    }, new LabelIdSource() {
        @Override
        public List<String> allIds() {
            return List.of("A0000001", "B0000001");
        }

        @Override
        public List<String> idsOf(GroupId group) {
            return List.of("B0000001");
        }
    });

    private static final GroupId GROUP = new GroupId(new UUID(0, 1));

    @Test
    void forwardsChangesAndRefreshesWithEveryId() {
        service.created("A0000001");
        service.removed("B0000002");
        LabelSyncReport report = service.refresh(GROUP);

        // Everything is synchronised, but only the caller's labels are reported.
        assertEquals(1, report.total());
        assertEquals(List.of("B0000001"), report.added());
        assertEquals(List.of("A0000099"), report.removed());
        assertEquals(List.of("add A0000001", "remove B0000002", "synchronise [A0000001, B0000001]"), calls);
    }

    @Test
    void anUnreachableStoreNeverFailsAChangeButDoesFailARefresh() {
        down = true;

        assertDoesNotThrow(() -> service.created("A0000001"));
        assertDoesNotThrow(() -> service.removed("A0000001"));
        assertThrows(ServiceUnavailableException.class, () -> service.refresh(GROUP));
    }
}
