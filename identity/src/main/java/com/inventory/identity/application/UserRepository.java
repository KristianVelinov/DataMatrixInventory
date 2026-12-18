package com.inventory.identity.application;

import com.inventory.identity.domain.User;
import com.inventory.identity.domain.Username;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository {

    /** A user with the stored password hash. */
    record Account(User user, String passwordHash) {
    }

    Optional<Account> findByUsername(Username username);

    Optional<Account> findById(UUID id);

    /** @throws com.inventory.identity.domain.UsernameTakenException if the name is in use */
    void insert(User user, String passwordHash);

    void updateDisplayName(UUID id, String displayName);

    void updatePasswordHash(UUID id, String passwordHash);
}
