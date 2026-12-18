package com.inventory.db;

/** Safe patterns for {@code LIKE} and {@code ILIKE}. */
public final class Like {

    private Like() {
    }

    /** A pattern matching text that contains the term literally. */
    public static String contains(String term) {
        return "%" + escape(term) + "%";
    }

    /** Makes %, _ and \ match themselves instead of acting as wildcards. */
    static String escape(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
