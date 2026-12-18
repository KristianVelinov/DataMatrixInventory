package com.inventory.db;

import java.sql.Connection;
import java.sql.SQLException;

/** Work that needs the raw JDBC connection, for example batches or COPY. */
@FunctionalInterface
public interface SqlWork<T> {
    T apply(Connection connection) throws SQLException;
}
