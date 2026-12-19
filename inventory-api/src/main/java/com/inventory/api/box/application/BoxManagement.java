package com.inventory.api.box.application;

import com.inventory.api.box.BoxId;
import com.inventory.api.box.domain.BoxDetails;
import com.inventory.common.auth.GroupId;

/** Use cases that change the boxes of a group. Another group's boxes do not exist. */
public interface BoxManagement {

    BoxOverview create(GroupId group, BoxDetails details);

    /** Replaces all editable fields, provided the box is still at {@code expectedVersion}. */
    BoxOverview update(GroupId group, BoxId id, long expectedVersion, BoxDetails details);

    /** Moves the box, and with it everything inside. A blank location means unknown. */
    BoxOverview move(GroupId group, BoxId id, String location);

    /** Deletes an empty box. */
    void delete(GroupId group, BoxId id);
}
