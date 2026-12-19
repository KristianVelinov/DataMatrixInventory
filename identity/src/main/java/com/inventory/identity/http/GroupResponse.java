package com.inventory.identity.http;

import com.inventory.identity.application.GroupView;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * @param role       the caller's role
 * @param inviteCode {@code null} unless the caller is an owner
 */
record GroupResponse(
        UUID id,
        String name,
        String role,
        String inviteCode,
        List<Member> members,
        Instant createdAt) {

    record Member(UUID userId, String username, String displayName, String role, Instant joinedAt) {
    }

    static GroupResponse from(GroupView view) {
        return new GroupResponse(
                view.group().id().value(),
                view.group().name(),
                view.myRole().name(),
                view.showInviteCode() ? view.group().inviteCode().value() : null,
                view.members().stream()
                        .map(member -> new Member(
                                member.userId(),
                                member.username().value(),
                                member.displayName(),
                                member.role().name(),
                                member.joinedAt()))
                        .toList(),
                view.group().createdAt());
    }
}
