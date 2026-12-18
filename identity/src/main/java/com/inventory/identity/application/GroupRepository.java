package com.inventory.identity.application;

import com.inventory.common.auth.GroupId;
import com.inventory.common.auth.Role;
import com.inventory.identity.domain.Group;
import com.inventory.identity.domain.InviteCode;
import com.inventory.identity.domain.Member;
import com.inventory.identity.domain.Membership;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Groups and who belongs to them. */
public interface GroupRepository {

    Group insert(GroupId id, String name, InviteCode inviteCode);

    Optional<Group> find(GroupId id);

    Optional<Group> findByInviteCode(InviteCode inviteCode);

    /** Holds the group until the transaction ends, so membership rules can be checked safely. */
    void lock(GroupId id);

    void rename(GroupId id, String name);

    void changeInviteCode(GroupId id, InviteCode inviteCode);

    /** @throws com.inventory.identity.domain.GroupNotEmptyException while records refer to it */
    void delete(GroupId id);

    List<Membership> membershipsOf(UUID userId);

    /** Owners first, then by name. */
    List<Member> members(GroupId id);

    Optional<Role> roleOf(GroupId id, UUID userId);

    long ownerCount(GroupId id);

    /** Does nothing if the user is already a member. */
    void addMember(GroupId id, UUID userId, Role role);

    void changeRole(GroupId id, UUID userId, Role role);

    void removeMember(GroupId id, UUID userId);

    /** Makes the user owner of every group that has no members. */
    void adoptGroupsWithoutMembers(UUID userId);
}
