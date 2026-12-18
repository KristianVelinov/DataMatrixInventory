package com.inventory.common.auth;

/** Turns a session token into the account behind it. */
public interface Authenticator {

    /**
     * @throws UnauthenticatedException if the token is unknown or has expired
     * @throws com.inventory.common.client.ServiceUnavailableException if it cannot be checked
     */
    Account authenticate(String token);
}
