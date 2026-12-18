package com.inventory.common.auth;

/**
 * What a member may do in a group. A read-only role would be a new constant that returns
 * {@code false} from both methods, plus a migration allowing it in the database.
 */
public enum Role {
    /** Also manages the group and its members. */
    OWNER(true, true),
    MEMBER(true, false);

    private final boolean canWrite;
    private final boolean canManageGroup;

    Role(boolean canWrite, boolean canManageGroup) {
        this.canWrite = canWrite;
        this.canManageGroup = canManageGroup;
    }

    /** Whether the member may create, change, move or delete the group's records. */
    public boolean canWrite() {
        return canWrite;
    }

    public boolean canManageGroup() {
        return canManageGroup;
    }
}
