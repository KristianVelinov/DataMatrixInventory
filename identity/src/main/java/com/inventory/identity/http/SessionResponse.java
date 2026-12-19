package com.inventory.identity.http;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.inventory.identity.application.SessionView;
import com.inventory.identity.application.SignedIn;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * @param token only in the answer to signing up or in
 */
record SessionResponse(
        @JsonInclude(JsonInclude.Include.NON_NULL) String token,
        User user,
        List<Group> groups,
        Instant expiresAt) {

    record User(UUID id, String username, String displayName) {
    }

    record Group(UUID id, String name, String role) {
    }

    static SessionResponse from(SessionView view) {
        return of(null, view);
    }

    static SessionResponse from(SignedIn signedIn) {
        return of(signedIn.token(), signedIn.session());
    }

    private static SessionResponse of(String token, SessionView view) {
        return new SessionResponse(
                token,
                new User(view.user().id(), view.user().username().value(), view.user().displayName()),
                view.groups().stream()
                        .map(group -> new Group(
                                group.groupId().value(), group.groupName(), group.role().name()))
                        .toList(),
                view.expiresAt());
    }
}
