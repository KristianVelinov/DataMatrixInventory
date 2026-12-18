package com.inventory.identity.application;

import com.inventory.identity.domain.Membership;
import com.inventory.identity.domain.User;
import java.time.Instant;
import java.util.List;

/** Who a session belongs to and what they are a member of. */
public record SessionView(User user, List<Membership> groups, Instant expiresAt) {
}
