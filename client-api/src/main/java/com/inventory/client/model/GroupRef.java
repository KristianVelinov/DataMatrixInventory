package com.inventory.client.model;

import java.util.UUID;

/**
 * A group the signed-in user belongs to.
 *
 * @param role the user's role in it, such as {@code OWNER} or {@code MEMBER}
 */
public record GroupRef(UUID id, String name, String role) {

    public boolean canWrite() {
        return Roles.canWrite(role);
    }

    @Override
    public String toString() {
        return name;
    }
}
