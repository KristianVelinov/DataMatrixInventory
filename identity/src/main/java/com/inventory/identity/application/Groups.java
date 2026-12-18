package com.inventory.identity.application;

import com.inventory.common.auth.Account;
import com.inventory.common.auth.GroupId;
import com.inventory.common.auth.Role;
import java.util.UUID;

/**
 * Use cases around groups. A group the caller does not belong to does not exist for them.
 * Unless said otherwise, changes are for owners.
 */
public interface Groups {

    /** The creator becomes the owner. */
    GroupView create(Account actor, String name);

    /** Joins as a member. Joining again changes nothing. */
    GroupView join(Account actor, String inviteCode);

    GroupView get(Account actor, GroupId id);

    GroupView rename(Account actor, GroupId id, String name);

    /** Only a group without items, boxes and documents. */
    void delete(Account actor, GroupId id);

    /** The old code stops working. */
    GroupView newInviteCode(Account actor, GroupId id);

    GroupView changeRole(Account actor, GroupId id, UUID userId, Role role);

    /** Owners remove anyone; any member may remove themselves, that is, leave. */
    void removeMember(Account actor, GroupId id, UUID userId);
}
