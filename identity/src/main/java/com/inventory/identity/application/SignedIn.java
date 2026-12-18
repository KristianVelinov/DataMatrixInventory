package com.inventory.identity.application;

/** The result of signing up or in. The token is shown only here. */
public record SignedIn(String token, SessionView session) {

    @Override
    public String toString() {
        return "SignedIn[" + session.user().username() + "]";
    }
}
