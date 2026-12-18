package com.inventory.common.auth;

import com.inventory.common.client.ServiceClient;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * For services that do not own the accounts: asks the one that does, every time, so signing
 * out or leaving a group takes effect at once.
 */
public final class RemoteAuthenticator implements Authenticator {

    record User(UUID id, String username, String displayName) {
    }

    record Group(UUID id, Role role) {
    }

    record Session(User user, List<Group> groups) {
    }

    private final ServiceClient identity;

    public RemoteAuthenticator(ServiceClient identity) {
        this.identity = identity;
    }

    @Override
    public Account authenticate(String token) {
        ServiceClient.Reply reply = identity
                .with(Map.of(AuthHeaders.AUTHORIZATION, AuthHeaders.BEARER + token))
                .get("/api/v1/auth/session");
        if (reply.status() == 401) {
            throw new UnauthenticatedException("The session is not valid; sign in again");
        }
        Session session = identity.expect(reply, Session.class);
        return new Account(
                session.user().id(),
                session.user().username(),
                session.user().displayName(),
                session.groups().stream().collect(Collectors.toMap(
                        group -> new GroupId(group.id()), Group::role)));
    }
}
