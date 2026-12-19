package com.inventory.api.label;

import com.inventory.common.auth.GroupId;
import java.util.List;

/** The IDs that should have a label: all items, archived ones included, and all boxes. */
public interface LabelIdSource {

    /** Of every group. */
    List<String> allIds();

    List<String> idsOf(GroupId group);
}
