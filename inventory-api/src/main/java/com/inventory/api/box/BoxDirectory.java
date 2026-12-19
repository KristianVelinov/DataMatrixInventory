package com.inventory.api.box;

import com.inventory.common.auth.GroupId;

/** The only thing other features currently need to know about boxes. */
public interface BoxDirectory {
    /** Whether the group has this box. */
    boolean exists(GroupId group, BoxId id);
}
