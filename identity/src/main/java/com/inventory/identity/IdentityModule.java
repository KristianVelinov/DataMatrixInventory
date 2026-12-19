package com.inventory.identity;

import com.inventory.common.auth.Authenticator;
import com.inventory.common.http.HttpModule;
import com.inventory.common.http.Router;
import com.inventory.db.Database;
import com.inventory.db.Migrations;
import com.inventory.identity.application.AccountService;
import com.inventory.identity.application.AttemptLimiter;
import com.inventory.identity.application.GroupRepository;
import com.inventory.identity.application.GroupService;
import com.inventory.identity.application.Secrets;
import com.inventory.identity.http.AuthController;
import com.inventory.identity.http.GroupController;
import com.inventory.identity.persistence.JdbcGroupRepository;
import com.inventory.identity.persistence.JdbcSessionRepository;
import com.inventory.identity.persistence.JdbcUserRepository;
import com.inventory.identity.security.InMemoryAttemptLimiter;
import com.inventory.identity.security.Pbkdf2PasswordHasher;
import com.inventory.identity.security.RandomSecrets;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

/**
 * Accounts, sessions and groups: the composition root of this module. It currently runs inside
 * the inventory service and shares nothing with it but this class and {@link Authenticator},
 * so it can move into a service of its own.
 */
public final class IdentityModule implements HttpModule {

    /** Must be applied before the modules whose tables refer to groups. */
    public static final Migrations MIGRATIONS = new Migrations(
            "identity",
            "db/migration/identity",
            List.of("V001__accounts.sql"));

    private static final int ATTEMPTS = 10;
    private static final Duration ATTEMPT_WINDOW = Duration.ofMinutes(5);

    private final AccountService accounts;
    private final List<HttpModule> controllers;

    public IdentityModule(Database database, Clock clock, Duration sessionLifetime) {
        GroupRepository groups = new JdbcGroupRepository(database);
        Secrets secrets = new RandomSecrets();
        AttemptLimiter limiter = new InMemoryAttemptLimiter(clock, ATTEMPTS, ATTEMPT_WINDOW);
        this.accounts = new AccountService(
                database,
                new JdbcUserRepository(database),
                new JdbcSessionRepository(database),
                groups,
                new Pbkdf2PasswordHasher(Pbkdf2PasswordHasher.DEFAULT_ITERATIONS),
                secrets,
                limiter,
                clock,
                sessionLifetime);
        this.controllers = List.of(
                new AuthController(accounts),
                new GroupController(new GroupService(database, groups, secrets, limiter), accounts));
    }

    /** For services running in the same process. */
    public Authenticator authenticator() {
        return accounts;
    }

    @Override
    public void register(Router router) {
        controllers.forEach(controller -> controller.register(router));
    }
}
