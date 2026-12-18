package com.inventory.identity.application;

import com.inventory.common.auth.Account;
import com.inventory.common.auth.ForbiddenException;
import com.inventory.common.auth.GroupId;
import com.inventory.common.auth.Role;
import com.inventory.common.tx.Transactions;
import com.inventory.identity.domain.Group;
import com.inventory.identity.domain.GroupNotFoundException;
import com.inventory.identity.domain.InviteCode;
import com.inventory.identity.domain.LastOwnerException;
import com.inventory.identity.domain.MemberNotFoundException;
import com.inventory.identity.domain.UnknownInviteCodeException;
import java.util.UUID;
import java.util.function.Consumer;

public final class GroupService implements Groups {

    private final Transactions transactions;
    private final GroupRepository groups;
    private final Secrets secrets;
    private final AttemptLimiter limiter;

    public GroupService(Transactions transactions, GroupRepository groups, Secrets secrets, AttemptLimiter limiter) {
        this.transactions = transactions;
        this.groups = groups;
        this.secrets = secrets;
        this.limiter = limiter;
    }

    @Override
    public GroupView create(Account actor, String name) {
        String checked = Group.name(name);
        return transactions.write(() -> {
            GroupId id = new GroupId(UUID.randomUUID());
            groups.insert(id, checked, secrets.newInviteCode());
            groups.addMember(id, actor.userId(), Role.OWNER);
            return view(actor, id);
        });
    }

    @Override
    public GroupView join(Account actor, String inviteCode) {
        InviteCode code = new InviteCode(inviteCode);
        String key = "join:" + actor.userId();
        limiter.acquire(key);
        GroupView joined = transactions.write(() -> {
            GroupId id = groups.findByInviteCode(code).orElseThrow(UnknownInviteCodeException::new).id();
            groups.addMember(id, actor.userId(), Role.MEMBER);
            return view(actor, id);
        });
        limiter.succeeded(key);
        return joined;
    }

    @Override
    public GroupView get(Account actor, GroupId id) {
        return transactions.read(() -> view(actor, id));
    }

    @Override
    public GroupView rename(Account actor, GroupId id, String name) {
        String checked = Group.name(name);
        return manage(actor, id, group -> groups.rename(group, checked));
    }

    @Override
    public void delete(Account actor, GroupId id) {
        transactions.write(() -> {
            requireManager(actor, id);
            groups.delete(id);
            return null;
        });
    }

    @Override
    public GroupView newInviteCode(Account actor, GroupId id) {
        return manage(actor, id, group -> groups.changeInviteCode(group, secrets.newInviteCode()));
    }

    @Override
    public GroupView changeRole(Account actor, GroupId id, UUID userId, Role role) {
        return manage(actor, id, group -> {
            Role current = groups.roleOf(group, userId).orElseThrow(MemberNotFoundException::new);
            if (current.canManageGroup() && !role.canManageGroup()) {
                requireAnotherOwner(group);
            }
            groups.changeRole(group, userId, role);
        });
    }

    @Override
    public void removeMember(Account actor, GroupId id, UUID userId) {
        transactions.write(() -> {
            groups.lock(id);
            Role mine = roleOfMember(actor, id);
            if (!actor.userId().equals(userId) && !mine.canManageGroup()) {
                throw new ForbiddenException("Only an owner can remove other members");
            }
            Role theirs = groups.roleOf(id, userId).orElseThrow(MemberNotFoundException::new);
            if (theirs.canManageGroup()) {
                requireAnotherOwner(id);
            }
            groups.removeMember(id, userId);
            return null;
        });
    }

    /** A change by an owner, followed by the new state. */
    private GroupView manage(Account actor, GroupId id, Consumer<GroupId> change) {
        return transactions.write(() -> {
            requireManager(actor, id);
            change.accept(id);
            return view(actor, id);
        });
    }

    /**
     * Roles are read from the database inside the transaction, not from the session, and the
     * group is locked: two owners cannot both step down at the same moment.
     */
    private void requireManager(Account actor, GroupId id) {
        groups.lock(id);
        if (!roleOfMember(actor, id).canManageGroup()) {
            throw new ForbiddenException("Only an owner can manage the group");
        }
    }

    private Role roleOfMember(Account actor, GroupId id) {
        return groups.roleOf(id, actor.userId()).orElseThrow(GroupNotFoundException::new);
    }

    private void requireAnotherOwner(GroupId id) {
        if (groups.ownerCount(id) <= 1) {
            throw new LastOwnerException();
        }
    }

    private GroupView view(Account actor, GroupId id) {
        Role mine = roleOfMember(actor, id);
        Group group = groups.find(id).orElseThrow(GroupNotFoundException::new);
        return new GroupView(group, mine, groups.members(id), mine.canManageGroup());
    }
}
