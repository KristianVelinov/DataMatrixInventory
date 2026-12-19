package com.inventory.identity.persistence;

import com.inventory.db.Database;
import com.inventory.db.RowMapper;
import com.inventory.identity.application.UserRepository;
import com.inventory.identity.domain.User;
import com.inventory.identity.domain.Username;
import com.inventory.identity.domain.UsernameTakenException;
import java.util.Optional;
import java.util.UUID;

public final class JdbcUserRepository implements UserRepository {

    private static final String SELECT = "SELECT id, username, display_name, password_hash FROM users";

    private static final RowMapper<Account> ACCOUNT = row -> new Account(
            new User(row.getObject("id", UUID.class),
                    new Username(row.getString("username")),
                    row.getString("display_name")),
            row.getString("password_hash"));

    private final Database database;

    public JdbcUserRepository(Database database) {
        this.database = database;
    }

    @Override
    public Optional<Account> findByUsername(Username username) {
        return database.sql(SELECT + " WHERE username = :username")
                .param("username", username.value())
                .optional(ACCOUNT);
    }

    @Override
    public Optional<Account> findById(UUID id) {
        return database.sql(SELECT + " WHERE id = :id").param("id", id).optional(ACCOUNT);
    }

    @Override
    public void insert(User user, String passwordHash) {
        // ON CONFLICT, so that two simultaneous sign-ups cannot both succeed or fail obscurely.
        int inserted = database.sql("""
                INSERT INTO users (id, username, display_name, password_hash)
                VALUES (:id, :username, :displayName, :passwordHash)
                ON CONFLICT (username) DO NOTHING""")
                .param("id", user.id())
                .param("username", user.username().value())
                .param("displayName", user.displayName())
                .param("passwordHash", passwordHash)
                .update();
        if (inserted == 0) {
            throw new UsernameTakenException(user.username());
        }
    }

    @Override
    public void updateDisplayName(UUID id, String displayName) {
        database.sql("UPDATE users SET display_name = :displayName WHERE id = :id")
                .param("id", id)
                .param("displayName", displayName)
                .update();
    }

    @Override
    public void updatePasswordHash(UUID id, String passwordHash) {
        database.sql("UPDATE users SET password_hash = :passwordHash WHERE id = :id")
                .param("id", id)
                .param("passwordHash", passwordHash)
                .update();
    }
}
