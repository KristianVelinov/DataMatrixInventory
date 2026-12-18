package com.inventory.identity.application;

/** Slows down guessing. */
public interface AttemptLimiter {

    /**
     * Counts an attempt before it is made, so that many parallel guesses cannot all pass.
     *
     * @throws com.inventory.identity.domain.TooManyAttemptsException if the key is blocked
     */
    void acquire(String key);

    /** Forgets the attempts after a successful one. */
    void succeeded(String key);
}
