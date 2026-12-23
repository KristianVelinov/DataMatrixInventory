package com.inventory.client.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * @param role       the signed-in user's role
 * @param inviteCode {@code null} unless the user is an owner
 */
public record Group(
        UUID id, String name, String role, String inviteCode, List<Member> members, Instant createdAt) {
}
