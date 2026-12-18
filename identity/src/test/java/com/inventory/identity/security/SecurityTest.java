package com.inventory.identity.security;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.inventory.identity.domain.TooManyAttemptsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

class SecurityTest {

    @Test
    void hashesAreSaltedAndKeepTheirCost() {
        Pbkdf2PasswordHasher cheap = new Pbkdf2PasswordHasher(1_000);

        String first = cheap.hash("парола-парола");

        assertTrue(first.startsWith("pbkdf2-sha256$1000$"), first);
        assertNotEquals(first, cheap.hash("парола-парола"));
        assertTrue(cheap.matches("парола-парола", first));
        assertFalse(cheap.matches("парола-паролА", first));
        // A later, more expensive setting still verifies old hashes.
        assertTrue(new Pbkdf2PasswordHasher(2_000).matches("парола-парола", first));
    }

    /** A published PBKDF2-HMAC-SHA256 test vector. */
    @Test
    void agreesWithTheStandardAlgorithm() {
        byte[] expected = HexFormat.of().parseHex(
                "c5e478d59288c841aa530db6845c4c8d962893a001ce4e11a4963873aa98134a");
        String stored = "pbkdf2-sha256$4096$" + java.util.Base64.getEncoder().encodeToString("salt".getBytes())
                + "$" + java.util.Base64.getEncoder().encodeToString(expected);

        assertTrue(new Pbkdf2PasswordHasher(1).matches("password", stored));
    }

    @Test
    void secretsAreRandomAndDigestsStable() {
        RandomSecrets secrets = new RandomSecrets();
        String token = secrets.newSessionToken();

        assertEquals(43, token.length());
        assertNotEquals(token, secrets.newSessionToken());
        assertArrayEquals(secrets.digest(token), secrets.digest(token));
        assertEquals(32, secrets.digest(token).length);
        assertTrue(secrets.newInviteCode().value().matches("[A-HJ-NP-Z2-9]{4}(-[A-HJ-NP-Z2-9]{4}){2}"));
    }

    @Test
    void blocksAfterTooManyAttemptsUntilTheWindowEnds() {
        MovingClock clock = new MovingClock();
        InMemoryAttemptLimiter limiter = new InMemoryAttemptLimiter(clock, 3, Duration.ofMinutes(5));

        for (int i = 0; i < 3; i++) {
            limiter.acquire("a");
        }
        assertThrows(TooManyAttemptsException.class, () -> limiter.acquire("a"));
        assertDoesNotThrow(() -> limiter.acquire("b"));

        clock.now = clock.now.plus(Duration.ofMinutes(5));
        assertDoesNotThrow(() -> limiter.acquire("a"));
    }

    @Test
    void successForgetsEarlierAttempts() {
        InMemoryAttemptLimiter limiter = new InMemoryAttemptLimiter(new MovingClock(), 2, Duration.ofMinutes(5));
        limiter.acquire("a");
        limiter.acquire("a");
        limiter.succeeded("a");

        assertDoesNotThrow(() -> limiter.acquire("a"));
    }

    private static final class MovingClock extends Clock {
        private Instant now = Instant.parse("2026-11-29T12:00:00Z");

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
