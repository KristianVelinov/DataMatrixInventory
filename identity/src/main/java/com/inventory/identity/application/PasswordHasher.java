package com.inventory.identity.application;

/** Turns passwords into something safe to store. */
public interface PasswordHasher {

    String hash(String password);

    boolean matches(String password, String hash);
}
