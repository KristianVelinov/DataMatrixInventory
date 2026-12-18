package com.inventory.identity.application;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Sessions, identified by the digest of their token. */
public interface SessionRepository {

    record Session(UUID userId, Instant expiresAt) {
    }

    void insert(byte[] tokenDigest, UUID userId, Instant expiresAt);

    /** The session, unless it has expired by {@code now}. */
    Optional<Session> findActive(byte[] tokenDigest, Instant now);

    void delete(byte[] tokenDigest);

    /** Ends every session of the user except this one. */
    void deleteOthers(UUID userId, byte[] keptTokenDigest);

    void deleteExpired(Instant now);
}
