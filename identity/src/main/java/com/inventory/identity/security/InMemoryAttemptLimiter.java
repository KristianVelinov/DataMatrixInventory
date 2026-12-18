package com.inventory.identity.security;

import com.inventory.identity.application.AttemptLimiter;
import com.inventory.identity.domain.TooManyAttemptsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Allows a number of unsuccessful attempts per key within a time window. Kept in memory: a
 * restart forgets it, and several instances of the service would need a shared one.
 */
public final class InMemoryAttemptLimiter implements AttemptLimiter {

    private static final int CLEANUP_SIZE = 10_000;

    private record Window(Instant end, int attempts) {
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;
    private final int maxAttempts;
    private final Duration length;

    public InMemoryAttemptLimiter(Clock clock, int maxAttempts, Duration length) {
        this.clock = clock;
        this.maxAttempts = maxAttempts;
        this.length = length;
    }

    @Override
    public void acquire(String key) {
        Instant now = clock.instant();
        if (windows.size() >= CLEANUP_SIZE) {
            windows.values().removeIf(window -> !window.end().isAfter(now));
        }
        Window window = windows.compute(key, (ignored, old) -> old == null || !old.end().isAfter(now)
                ? new Window(now.plus(length), 1)
                // The window is not extended, so waiting always helps.
                : new Window(old.end(), Math.min(old.attempts() + 1, maxAttempts + 1)));
        if (window.attempts() > maxAttempts) {
            long seconds = Math.max(1, Duration.between(now, window.end()).toSeconds());
            throw new TooManyAttemptsException((seconds + 59) / 60);
        }
    }

    @Override
    public void succeeded(String key) {
        windows.remove(key);
    }
}
