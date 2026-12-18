package com.inventory.db;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A handwritten SQL statement with named parameters. Values are always bound, never inlined. */
public final class Query {

    private final Database database;
    private final NamedSql statement;
    private final Map<String, Object> params = new HashMap<>();

    Query(Database database, String sql) {
        this.database = database;
        this.statement = NamedSql.parse(sql);
    }

    public Query param(String name, Object value) {
        if (!statement.names().contains(name)) {
            throw new IllegalArgumentException("The statement has no parameter :" + name);
        }
        params.put(name, value);
        return this;
    }

    public Query params(Map<String, ?> values) {
        values.forEach(this::param);
        return this;
    }

    public <T> List<T> list(RowMapper<T> mapper) {
        return execute(prepared -> {
            try (ResultSet rows = prepared.executeQuery()) {
                List<T> result = new ArrayList<>();
                while (rows.next()) {
                    result.add(mapper.map(rows));
                }
                return result;
            }
        });
    }

    public <T> Optional<T> optional(RowMapper<T> mapper) {
        List<T> result = list(mapper);
        if (result.size() > 1) {
            throw new IllegalStateException("Expected at most one row, got " + result.size());
        }
        return result.stream().findFirst();
    }

    public <T> T single(RowMapper<T> mapper) {
        return optional(mapper).orElseThrow(() -> new IllegalStateException("Expected one row, got none"));
    }

    /** Runs an INSERT, UPDATE or DELETE and returns the number of affected rows. */
    public int update() {
        return execute(PreparedStatement::executeUpdate);
    }

    @FunctionalInterface
    private interface Execution<T> {
        T run(PreparedStatement prepared) throws SQLException;
    }

    private <T> T execute(Execution<T> execution) {
        return database.withConnection(connection -> {
            try (PreparedStatement prepared = connection.prepareStatement(statement.sql())) {
                bind(prepared);
                return execution.run(prepared);
            }
        });
    }

    private void bind(PreparedStatement prepared) throws SQLException {
        List<String> names = statement.names();
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            if (!params.containsKey(name)) {
                throw new IllegalStateException("No value for parameter :" + name);
            }
            Object value = params.get(name);
            // The driver does not accept Instant directly.
            if (value instanceof Instant instant) {
                value = instant.atOffset(ZoneOffset.UTC);
            }
            prepared.setObject(i + 1, value);
        }
    }
}
