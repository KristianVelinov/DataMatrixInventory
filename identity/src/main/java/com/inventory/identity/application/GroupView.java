package com.inventory.identity.application;

import com.inventory.common.auth.Role;
import com.inventory.identity.domain.Group;
import com.inventory.identity.domain.Member;
import java.util.List;

/**
 * A group as one member sees it.
 *
 * @param showInviteCode only owners may see the code
 */
public record GroupView(Group group, Role myRole, List<Member> members, boolean showInviteCode) {
}
