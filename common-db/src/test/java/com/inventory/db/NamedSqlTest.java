package com.inventory.db;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class NamedSqlTest {

    @Test
    void replacesNamesInOrderIncludingRepeats() {
        NamedSql parsed = NamedSql.parse("SELECT * FROM t WHERE a = :a OR b = :b2 OR c = :a");

        assertEquals("SELECT * FROM t WHERE a = ? OR b = ? OR c = ?", parsed.sql());
        assertEquals(List.of("a", "b2", "a"), parsed.names());
    }

    @Test
    void leavesCastsLiteralsIdentifiersAndCommentsAlone() {
        String sql = "SELECT x::text, 'it''s :no', \"a:b\" /* :no */ FROM t -- :no\nWHERE y = :yes::int";

        NamedSql parsed = NamedSql.parse(sql);

        assertEquals(sql.replace(":yes", "?"), parsed.sql());
        assertEquals(List.of("yes"), parsed.names());
    }
}
