package com.inventory.identity.domain;

import com.inventory.common.auth.GroupId;
import com.inventory.common.auth.Role;

/** A group as seen by one of its members. */
public record Membership(GroupId groupId, String groupName, Role role) {
}
