package com.inventory.common.http;

import com.inventory.common.auth.Account;
import com.inventory.common.auth.AuthHeaders;
import com.inventory.common.auth.Authenticator;
import com.inventory.common.auth.Caller;
import com.inventory.common.auth.ForbiddenException;
import com.inventory.common.auth.GroupId;
import com.inventory.common.auth.Role;
import com.inventory.common.auth.UnauthenticatedException;
import com.inventory.common.error.InvalidValueException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.function.UnaryOperator;

/** Checks the session token, the group membership and the role, or the service key. */
public final class TokenAccessGuard implements AccessGuard {

    private final Authenticator authenticator;
    private final byte[] serviceKey;

    public TokenAccessGuard(Authenticator authenticator) {
        this(authenticator, null);
    }

    /** @param serviceKey accepted on {@link Access#SERVICE} routes; {@code null} refuses them all */
    public TokenAccessGuard(Authenticator authenticator, String serviceKey) {
        this.authenticator = authenticator;
        this.serviceKey = serviceKey == null ? null : serviceKey.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public Caller check(Access access, UnaryOperator<String> header) {
        return switch (access) {
            case PUBLIC -> Caller.anonymous();
            case SERVICE -> service(header);
            case ACCOUNT -> {
                String token = token(header);
                yield Caller.signedIn(authenticator.authenticate(token), token);
            }
            case GROUP_READ, GROUP_WRITE -> member(access, header);
        };
    }

    private Caller member(Access access, UnaryOperator<String> header) {
        String token = token(header);
        Account account = authenticator.authenticate(token);
        String named = header.apply(AuthHeaders.GROUP);
        if (named == null || named.isBlank()) {
            throw new InvalidValueException(AuthHeaders.GROUP, "header is required");
        }
        GroupId group = GroupId.parse(named.strip());
        Role role = account.groups().get(group);
        if (role == null) {
            // The same answer whether or not the group exists.
            throw new ForbiddenException("You are not a member of this group");
        }
        if (access == Access.GROUP_WRITE && !role.canWrite()) {
            throw new ForbiddenException("Your role in this group allows viewing only");
        }
        return Caller.inGroup(account, token, group);
    }

    private Caller service(UnaryOperator<String> header) {
        String given = header.apply(AuthHeaders.SERVICE_KEY);
        // Compared in constant time.
        if (serviceKey == null || given == null
                || !MessageDigest.isEqual(serviceKey, given.getBytes(StandardCharsets.UTF_8))) {
            throw new ForbiddenException("This endpoint is for internal use");
        }
        return Caller.anonymous();
    }

    private static String token(UnaryOperator<String> header) {
        String value = header.apply(AuthHeaders.AUTHORIZATION);
        if (value == null || !value.regionMatches(true, 0, AuthHeaders.BEARER, 0, AuthHeaders.BEARER.length())) {
            throw new UnauthenticatedException("Sign in to use this");
        }
        String token = value.substring(AuthHeaders.BEARER.length()).strip();
        // Our tokens are base64url; anything else is not worth looking up.
        if (!token.matches("[A-Za-z0-9_-]{20,200}")) {
            throw new UnauthenticatedException("The session is not valid; sign in again");
        }
        return token;
    }
}
