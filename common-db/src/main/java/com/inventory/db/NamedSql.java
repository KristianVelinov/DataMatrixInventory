package com.inventory.db;

import java.util.ArrayList;
import java.util.List;

/** Converts {@code :name} placeholders to JDBC's positional {@code ?}. */
record NamedSql(String sql, List<String> names) {

    static NamedSql parse(String source) {
        StringBuilder sql = new StringBuilder(source.length());
        List<String> names = new ArrayList<>();
        int i = 0;
        while (i < source.length()) {
            char c = source.charAt(i);
            int end;
            if (c == '\'' || c == '"') {
                end = after(source, String.valueOf(c), i + 1);
            } else if (source.startsWith("--", i)) {
                end = after(source, "\n", i + 2);
            } else if (source.startsWith("/*", i)) {
                end = after(source, "*/", i + 2);
            } else if (source.startsWith("::", i)) {
                end = i + 2; // PostgreSQL cast
            } else if (c == ':' && i + 1 < source.length() && isNameStart(source.charAt(i + 1))) {
                int nameEnd = i + 2;
                while (nameEnd < source.length() && isNamePart(source.charAt(nameEnd))) {
                    nameEnd++;
                }
                names.add(source.substring(i + 1, nameEnd));
                sql.append('?');
                i = nameEnd;
                continue;
            } else {
                end = i + 1;
            }
            sql.append(source, i, end);
            i = end;
        }
        return new NamedSql(sql.toString(), List.copyOf(names));
    }

    private static int after(String source, String terminator, int from) {
        int found = source.indexOf(terminator, from);
        return found < 0 ? source.length() : found + terminator.length();
    }

    private static boolean isNameStart(char c) {
        return Character.isLetter(c) || c == '_';
    }

    private static boolean isNamePart(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }
}
