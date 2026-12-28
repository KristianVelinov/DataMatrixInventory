package com.inventory.common.http;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.inventory.common.auth.Account;
import com.inventory.common.auth.AuthHeaders;
import com.inventory.common.auth.Caller;
import com.inventory.common.auth.ForbiddenException;
import com.inventory.common.auth.GroupId;
import com.inventory.common.auth.Role;
import com.inventory.common.auth.UnauthenticatedException;
import com.inventory.common.error.InvalidValueException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TokenAccessGuardTest {

    private static final String TOKEN = "t".repeat(43);
    private static final String KEY = "k".repeat(32);
    private static final GroupId MINE = new GroupId(UUID.randomUUID());
    private static final GroupId OTHER = new GroupId(UUID.randomUUID());

    private final TokenAccessGuard guard = new TokenAccessGuard(token -> {
        if (!token.equals(TOKEN)) {
            throw new UnauthenticatedException("unknown");
        }
        return new Account(UUID.randomUUID(), "ivan", "Иван", Map.of(MINE, Role.MEMBER));
    }, KEY);

    @Test
    void publicRoutesNeedNothing() {
        assertDoesNotThrow(() -> guard.check(Access.PUBLIC, name -> null));
    }

    @Test
    void everythingElseNeedsAKnownToken() {
        for (Access access : new Access[] {Access.ACCOUNT, Access.GROUP_READ, Access.GROUP_WRITE}) {
            assertThrows(UnauthenticatedException.class, () -> guard.check(access, name -> null));
            assertThrows(UnauthenticatedException.class,
                    () -> check(access, "x".repeat(43), MINE.toString()));
            assertThrows(UnauthenticatedException.class, () -> check(access, "short", MINE.toString()));
        }
    }

    @Test
    void groupRoutesNeedMembershipOfTheNamedGroup() {
        assertEquals(MINE, check(Access.GROUP_READ, TOKEN, MINE.toString()).group());
        assertEquals(MINE, check(Access.GROUP_WRITE, TOKEN, MINE.toString()).credentials().group());
        assertThrows(ForbiddenException.class, () -> check(Access.GROUP_READ, TOKEN, OTHER.toString()));
        assertThrows(InvalidValueException.class, () -> check(Access.GROUP_READ, TOKEN, null));
        assertThrows(InvalidValueException.class, () -> check(Access.GROUP_READ, TOKEN, "1-2-3-4-5"));
    }

    @Test
    void anAccountRouteNeedsNoGroupAndOffersNone() {
        Caller caller = check(Access.ACCOUNT, TOKEN, OTHER.toString());

        assertEquals("ivan", caller.account().username());
        assertThrows(IllegalStateException.class, caller::group);
    }

    @Test
    void serviceRoutesNeedTheServiceKeyAndNothingElseOpensThem() {
        guard.check(Access.SERVICE, Map.of(AuthHeaders.SERVICE_KEY, KEY)::get);

        assertThrows(ForbiddenException.class, () -> guard.check(Access.SERVICE, name -> null));
        assertThrows(ForbiddenException.class,
                () -> guard.check(Access.SERVICE, Map.of(AuthHeaders.SERVICE_KEY, KEY + "x")::get));
        assertThrows(ForbiddenException.class, () -> check(Access.SERVICE, TOKEN, MINE.toString()));
        assertThrows(ForbiddenException.class, () -> new TokenAccessGuard(token -> null)
                .check(Access.SERVICE, Map.of(AuthHeaders.SERVICE_KEY, KEY)::get));
    }

    private Caller check(Access access, String token, String group) {
        Map<String, String> headers = new HashMap<>();
        headers.put(AuthHeaders.AUTHORIZATION, "Bearer " + token);
        headers.put(AuthHeaders.GROUP, group);
        return guard.check(access, headers::get);
    }
}
