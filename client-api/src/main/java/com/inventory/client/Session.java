package com.inventory.client;

import java.util.UUID;

/**
 * The token and the chosen group, sent with every request. Safe to read from any thread.
 */
public final class Session {

    private record State(String token, UUID group) {
    }

    private volatile State state = new State(null, null);

    public String token() {
        return state.token();
    }

    public UUID group() {
        return state.group();
    }

    public boolean isSignedIn() {
        return state.token() != null;
    }

    /** Continues an earlier session, for example one remembered between program starts. */
    public synchronized void resume(String token) {
        state = new State(token, null);
    }

    public synchronized void selectGroup(UUID group) {
        state = new State(state.token(), group);
    }

    public synchronized void clear() {
        state = new State(null, null);
    }
}
