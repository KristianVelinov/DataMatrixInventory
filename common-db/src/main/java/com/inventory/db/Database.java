package com.inventory.db;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;
import com.inventory.common.tx.Transactions;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Supplier;
import javax.sql.DataSource;

/** Entry point for SQL and the JDBC implementation of {@link Transactions}. */
public final class Database implements Transactions {

    private final DataSource dataSource;
    private final ThreadLocal<Connection> current = new ThreadLocal<>();

    public Database(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public Query sql(String sql) {
        return new Query(this, sql);
    }

    @Override
    public <T> T write(Supplier<T> work) {
        return transaction(Connection.TRANSACTION_READ_COMMITTED, false, work);
    }

    @Override
    public <T> T read(Supplier<T> work) {
        return transaction(Connection.TRANSACTION_REPEATABLE_READ, true, work);
    }

    /** Uses the open transaction of this thread, or a short auto-commit connection. */
    public <T> T withConnection(SqlWork<T> work) {
        try {
            Connection open = current.get();
            if (open != null) {
                return work.apply(open);
            }
            try (Connection connection = dataSource.getConnection()) {
                return work.apply(connection);
            }
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    public boolean isReachable() {
        try (Connection connection = dataSource.getConnection()) {
            return connection.isValid(2);
        } catch (SQLException e) {
            return false;
        }
    }

    private <T> T transaction(int isolation, boolean readOnly, Supplier<T> work) {
        if (current.get() != null) {
            return work.get();
        }
        // The pool restores auto-commit, isolation and read-only when the connection is returned.
        try (Connection connection = dataSource.getConnection()) {
            connection.setTransactionIsolation(isolation);
            connection.setReadOnly(readOnly);
            connection.setAutoCommit(false);
            current.set(connection);
            boolean committed = false;
            try {
                T result = work.get();
                connection.commit();
                committed = true;
                return result;
            } finally {
                current.remove();
                if (!committed) {
                    rollbackQuietly(connection);
                }
            }
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    private static void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException e) {
            // Keep the original failure; the pool discards broken connections.
            System.getLogger(Database.class.getName()).log(System.Logger.Level.WARNING, "Rollback failed", e);
        }
    }

    private static RuntimeException translate(SQLException e) {
        String state = e.getSQLState() == null ? "" : e.getSQLState();
        // Class 23: constraint violation. 40001/40P01: serialisation failure and deadlock.
        if (state.startsWith("23") || state.equals("40001") || state.equals("40P01")) {
            return new DomainException(ErrorType.CONFLICT,
                    "The change conflicts with the current data; reload and try again", e);
        }
        return new DataAccessException("Database operation failed", e);
    }
}
