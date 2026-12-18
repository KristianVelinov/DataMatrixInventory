package com.inventory.identity.application;

import com.inventory.common.auth.Account;
import com.inventory.common.auth.Authenticator;
import com.inventory.common.auth.UnauthenticatedException;
import com.inventory.common.error.InvalidValueException;
import com.inventory.common.tx.Transactions;
import com.inventory.identity.domain.BadCredentialsException;
import com.inventory.identity.domain.Membership;
import com.inventory.identity.domain.Password;
import com.inventory.identity.domain.User;
import com.inventory.identity.domain.Username;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Sign-up, sign-in and sessions. Password hashing is deliberately slow and always happens
 * outside database transactions.
 */
public final class AccountService implements Accounts, Authenticator {

    private final Transactions transactions;
    private final UserRepository users;
    private final SessionRepository sessions;
    private final GroupRepository groups;
    private final PasswordHasher hasher;
    private final Secrets secrets;
    private final AttemptLimiter limiter;
    private final Clock clock;
    private final Duration sessionLifetime;
    /** Checked for unknown usernames, so they take as long to reject as known ones. */
    private final String decoyHash;

    public AccountService(
            Transactions transactions,
            UserRepository users,
            SessionRepository sessions,
            GroupRepository groups,
            PasswordHasher hasher,
            Secrets secrets,
            AttemptLimiter limiter,
            Clock clock,
            Duration sessionLifetime) {
        this.transactions = transactions;
        this.users = users;
        this.sessions = sessions;
        this.groups = groups;
        this.hasher = hasher;
        this.secrets = secrets;
        this.limiter = limiter;
        this.clock = clock;
        this.sessionLifetime = sessionLifetime;
        this.decoyHash = hasher.hash(secrets.newSessionToken());
    }

    @Override
    public SignedIn signUp(String username, String displayName, String password) {
        Username name = new Username(username);
        User user = new User(UUID.randomUUID(), name,
                displayName == null || displayName.isBlank() ? name.value() : displayName);
        String hash = hasher.hash(Password.forAccount(password, name, "password").value());
        return transactions.write(() -> {
            users.insert(user, hash);
            // Records from before accounts existed go to the first person who signs up.
            groups.adoptGroupsWithoutMembers(user.id());
            return startSession(user);
        });
    }

    @Override
    public SignedIn signIn(String username, String password) {
        if (username == null || username.isBlank()) {
            throw new InvalidValueException("username", "is required");
        }
        if (password == null || password.isEmpty()) {
            throw new InvalidValueException("password", "is required");
        }
        Username name;
        try {
            name = new Username(username);
        } catch (InvalidValueException impossible) {
            throw new BadCredentialsException();
        }
        if (password.length() > Password.MAX_LENGTH) {
            throw new BadCredentialsException();
        }
        String key = "sign-in:" + name;
        limiter.acquire(key);
        UserRepository.Account account = transactions.read(() -> users.findByUsername(name)).orElse(null);
        boolean matches = hasher.matches(password, account == null ? decoyHash : account.passwordHash());
        if (account == null || !matches) {
            throw new BadCredentialsException();
        }
        limiter.succeeded(key);
        return transactions.write(() -> {
            sessions.deleteExpired(clock.instant());
            return startSession(account.user());
        });
    }

    @Override
    public void signOut(String token) {
        transactions.write(() -> {
            sessions.delete(secrets.digest(token));
            return null;
        });
    }

    @Override
    public Account authenticate(String token) {
        SessionView view = session(token);
        return new Account(
                view.user().id(),
                view.user().username().value(),
                view.user().displayName(),
                view.groups().stream().collect(Collectors.toMap(Membership::groupId, Membership::role)));
    }

    @Override
    public SessionView session(String token) {
        return transactions.read(() -> {
            SessionRepository.Session session = sessions.findActive(secrets.digest(token), clock.instant())
                    .orElseThrow(AccountService::invalidSession);
            User user = users.findById(session.userId()).orElseThrow(AccountService::invalidSession).user();
            return new SessionView(user, groups.membershipsOf(user.id()), session.expiresAt());
        });
    }

    @Override
    public SessionView rename(Account account, String token, String displayName) {
        String name = User.displayName(displayName);
        transactions.write(() -> {
            users.updateDisplayName(account.userId(), name);
            return null;
        });
        return session(token);
    }

    @Override
    public void changePassword(Account account, String token, String currentPassword, String newPassword) {
        Password replacement = Password.forAccount(newPassword, new Username(account.username()), "newPassword");
        if (currentPassword == null || currentPassword.isEmpty()
                || currentPassword.length() > Password.MAX_LENGTH) {
            throw new InvalidValueException("currentPassword", "is not correct");
        }
        // A stolen session must not allow unlimited guessing of the password.
        String key = "password:" + account.userId();
        limiter.acquire(key);
        String stored = transactions.read(() -> users.findById(account.userId()))
                .orElseThrow(AccountService::invalidSession)
                .passwordHash();
        if (!hasher.matches(currentPassword, stored)) {
            // Not 401: the session itself is fine.
            throw new InvalidValueException("currentPassword", "is not correct");
        }
        limiter.succeeded(key);
        String hash = hasher.hash(replacement.value());
        transactions.write(() -> {
            users.updatePasswordHash(account.userId(), hash);
            sessions.deleteOthers(account.userId(), secrets.digest(token));
            return null;
        });
    }

    private SignedIn startSession(User user) {
        String token = secrets.newSessionToken();
        Instant expiresAt = clock.instant().plus(sessionLifetime);
        sessions.insert(secrets.digest(token), user.id(), expiresAt);
        return new SignedIn(token, new SessionView(user, groups.membershipsOf(user.id()), expiresAt));
    }

    private static UnauthenticatedException invalidSession() {
        return new UnauthenticatedException("The session is not valid; sign in again");
    }
}
