package com.inventory.api.record;

import com.inventory.common.auth.GroupId;

/** Finds one kind of record by its scanned ID. A new kind adds an implementation. */
public interface RecordResolver {

    /** For example {@code item}. */
    String type();

    /** Whether IDs like this one are of this kind. */
    boolean handles(String id);

    /** The group's record as its API shows it. Throws a NOT_FOUND error if there is none. */
    Object find(GroupId group, String id);
}
