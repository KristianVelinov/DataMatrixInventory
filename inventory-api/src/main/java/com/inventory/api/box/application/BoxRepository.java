package com.inventory.api.box.application;

import com.inventory.api.box.BoxId;
import com.inventory.api.box.domain.Box;
import com.inventory.api.box.domain.BoxDetails;
import com.inventory.api.box.domain.BoxVersionConflictException;
import com.inventory.common.auth.GroupId;
import java.util.Optional;

/** Storage of single boxes. */
public interface BoxRepository {

    Optional<Box> findById(GroupId group, BoxId id);

    Box insert(GroupId group, BoxId id, BoxDetails details);

    /** @throws BoxVersionConflictException if the stored version differs from {@code box.version()} */
    Box update(GroupId group, Box box);

    void delete(GroupId group, BoxId id);
}
