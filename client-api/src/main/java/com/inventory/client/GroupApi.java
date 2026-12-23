package com.inventory.client;

import com.inventory.client.model.Group;
import com.inventory.client.model.GroupRef;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Groups and their members. */
public final class GroupApi {

    private static final String BASE = "/api/v1/groups";

    private record GroupList(List<GroupRef> groups) {
    }

    private final Transport inventory;

    GroupApi(Transport inventory) {
        this.inventory = inventory;
    }

    public List<GroupRef> mine() {
        return inventory.get(BASE, GroupList.class).groups();
    }

    public Group create(String name) {
        return inventory.post(BASE, Map.of("name", name), Group.class);
    }

    public Group join(String inviteCode) {
        return inventory.post(BASE + "/join", Map.of("inviteCode", inviteCode), Group.class);
    }

    public Group get(UUID id) {
        return inventory.get(path(id), Group.class);
    }

    public Group rename(UUID id, String name) {
        return inventory.put(path(id), Map.of("name", name), Group.class);
    }

    /** Only an empty group can be deleted. */
    public void delete(UUID id) {
        inventory.delete(path(id));
    }

    public Group newInviteCode(UUID id) {
        return inventory.post(path(id) + "/invite-code", null, Group.class);
    }

    public Group changeRole(UUID id, UUID userId, String role) {
        return inventory.put(path(id) + "/members/" + userId, Map.of("role", role), Group.class);
    }

    /** Removes a member; with the own user ID, leaves the group. */
    public void removeMember(UUID id, UUID userId) {
        inventory.delete(path(id) + "/members/" + userId);
    }

    private static String path(UUID id) {
        return BASE + "/" + id;
    }
}
