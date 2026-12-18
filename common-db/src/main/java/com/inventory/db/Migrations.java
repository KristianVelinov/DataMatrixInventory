package com.inventory.db;

import java.util.List;

/**
 * The schema owned by one module.
 *
 * @param module   name under which applied versions are recorded
 * @param location classpath directory holding the scripts
 * @param scripts  file names {@code V<number>__<name>.sql} in ascending order
 */
public record Migrations(String module, String location, List<String> scripts) {

    public Migrations {
        scripts = List.copyOf(scripts);
    }
}
