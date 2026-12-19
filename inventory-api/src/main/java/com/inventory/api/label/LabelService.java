package com.inventory.api.label;

import com.inventory.common.auth.GroupId;
import java.lang.System.Logger.Level;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Consumer;

/** Keeps the label store in step with the database. */
public final class LabelService implements LabelNotifier {

    private static final System.Logger LOG = System.getLogger(LabelService.class.getName());

    private final LabelStore store;
    private final LabelIdSource ids;
    /*
     * Single changes may run side by side, but not during a refresh. Otherwise a refresh could
     * read the IDs, a new item be labelled, and the refresh then remove that label as unused.
     */
    private final ReadWriteLock lock = new ReentrantReadWriteLock(true);

    public LabelService(LabelStore store, LabelIdSource ids) {
        this.store = store;
        this.ids = ids;
    }

    @Override
    public void created(String id) {
        change(id, store::add);
    }

    @Override
    public void removed(String id) {
        change(id, store::remove);
    }

    /** The IDs of the group that should have a label. */
    public List<String> idsOf(GroupId group) {
        return ids.idsOf(group);
    }

    /**
     * Repairs the whole label store, which all groups share. The report tells the caller about
     * their own labels only; removed labels belonged to no existing record.
     */
    public LabelSyncReport refresh(GroupId group) {
        Lock exclusive = lock.writeLock();
        exclusive.lock();
        try {
            LabelSyncReport report = store.synchronise(ids.allIds());
            Set<String> own = new HashSet<>(ids.idsOf(group));
            return new LabelSyncReport(
                    own.size(),
                    report.added().stream().filter(own::contains).toList(),
                    report.removed(),
                    report.unreadableRemoved(),
                    report.duplicatesRemoved());
        } finally {
            exclusive.unlock();
        }
    }

    private void change(String id, Consumer<String> operation) {
        Lock shared = lock.readLock();
        shared.lock();
        try {
            operation.accept(id);
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Label for " + id + " not updated (" + e.getMessage()
                    + "). Refresh the labels once the cause is fixed.");
        } finally {
            shared.unlock();
        }
    }
}
