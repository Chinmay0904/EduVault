package com.studentrecords.util;

/** Small helpers shared by the DAO layer. */
public final class SqlUtils {

    private SqlUtils() {
    }

    /**
     * Escapes LIKE/ILIKE metacharacters so that user input can never act as a wildcard.
     * PostgreSQL treats a backslash as the default escape character.
     *
     * <p>{@code "%"} becomes {@code "\%"} and {@code "_"} becomes {@code "\_"}.</p>
     */
    public static String escapeLike(String value) {
        if (value == null) {
            return null;
        }
        StringBuilder escaped = new StringBuilder(value.length() + 8);
        for (char c : value.toCharArray()) {
            switch (c) {
                case '\\' -> escaped.append("\\\\");
                case '%' -> escaped.append("\\%");
                case '_' -> escaped.append("\\_");
                default -> escaped.append(c);
            }
        }
        return escaped.toString();
    }

    /** Contains pattern: {@code %term%} with escaped wildcards. */
    public static String containsPattern(String value) {
        return "%" + escapeLike(value) + "%";
    }

    /** Prefix pattern: {@code term%} with escaped wildcards. */
    public static String prefixPattern(String value) {
        return escapeLike(value) + "%";
    }
}
