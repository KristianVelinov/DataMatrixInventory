package com.inventory.identity.persistence;

import com.inventory.db.Database;
import com.inventory.identity.application.SessionRepository;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

public final class JdbcSessionRepository implements SessionRepository {

    private final Database database;

    public JdbcSessionRepository(Database database) {
        this.database = database;
    }

    @Override
    public void insert(byte[] tokenDigest, UUID userId, Instant expiresAt) {
        database.sql("INSERT INTO sessions (token_hash, user_id, expires_at) VALUES (:hash, :user, :expires)")
                .param("hash", tokenDigest)
                .param("user", userId)
                .param("expires", expiresAt)
                .update();
    }

    @Override
    public Optional<Session> findActive(byte[] tokenDigest, Instant now) {
        return database.sql("""
                SELECT user_id, expires_at FROM sessions
                 WHERE token_hash = :hash AND expires_at > :now""")
                .param("hash", tokenDigest)
                .param("now", now)
                .optional(row -> new Session(
                        row.getObject("user_id", UUID.class),
                        row.getObject("expires_at", OffsetDateTime.class).toInstant()));
    }

    @Override
    public void delete(byte[] tokenDigest) {
        database.sql("DELETE FROM sessions WHERE token_hash = :hash").param("hash", tokenDigest).update();
    }

    @Override
    public void deleteOthers(UUID userId, byte[] keptTokenDigest) {
        database.sql("DELETE FROM sessions WHERE user_id = :user AND token_hash <> :hash")
                .param("user", userId)
                .param("hash", keptTokenDigest)
                .update();
    }

    @Override
    public void deleteExpired(Instant now) {
        database.sql("DELETE FROM sessions WHERE expires_at <= :now").param("now", now).update();
    }
}
