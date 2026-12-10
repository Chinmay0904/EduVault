package com.studentrecords.util;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Builds sortable header links while preserving the active filters.
 * Keeps link construction out of the template.
 */
public class TableSorter {

    private final Map<String, String> params;
    private final String sort;
    private final String direction;

    public TableSorter(Map<String, String> params, String sort, String direction) {
        this.params = params;
        this.sort = sort;
        this.direction = direction;
    }

    /** URL that sorts by {@code key}, flipping the direction when it is already active. */
    public String url(String key) {
        Map<String, String> query = new LinkedHashMap<>(params);
        query.put("sort", key);
        query.put("direction", nextDirection(key));
        query.remove("page");
        return "/students?" + QueryString.of(query);
    }

    public String nextDirection(String key) {
        return isSortedBy(key) && "asc".equalsIgnoreCase(direction) ? "desc" : "asc";
    }

    public boolean isSortedBy(String key) {
        return key.equalsIgnoreCase(sort);
    }

    /** Value for the {@code aria-sort} attribute. */
    public String ariaSort(String key) {
        if (!isSortedBy(key)) {
            return "none";
        }
        return "asc".equalsIgnoreCase(direction) ? "ascending" : "descending";
    }

    public String indicator(String key) {
        if (!isSortedBy(key)) {
            return "↕";
        }
        return "asc".equalsIgnoreCase(direction) ? "↑" : "↓";
    }

    /** Encodes a map as a query string (values are URL-encoded, never concatenated into SQL). */
    public static final class QueryString {
        private QueryString() {
        }

        public static String of(Map<String, String> values) {
            StringBuilder sb = new StringBuilder();
            values.forEach((key, value) -> {
                if (value == null || value.isBlank()) {
                    return;
                }
                if (!sb.isEmpty()) {
                    sb.append('&');
                }
                sb.append(URLEncoder.encode(key, StandardCharsets.UTF_8))
                        .append('=')
                        .append(URLEncoder.encode(value, StandardCharsets.UTF_8));
            });
            return sb.toString();
        }
    }
}
