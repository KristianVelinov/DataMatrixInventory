package com.inventory.client.model;

/**
 * What a role allows, used to decide what to offer. The server enforces it either way. A role
 * this client does not know yet counts as view-only.
 */
public final class Roles {

    public static final String OWNER = "OWNER";
    public static final String MEMBER = "MEMBER";

    private Roles() {
    }

    public static boolean canWrite(String role) {
        return OWNER.equals(role) || MEMBER.equals(role);
    }

    public static boolean canManage(String role) {
        return OWNER.equals(role);
    }
}
