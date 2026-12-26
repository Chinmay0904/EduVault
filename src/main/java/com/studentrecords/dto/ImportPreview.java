package com.studentrecords.dto;

import java.time.Instant;
import java.util.*;

public record ImportPreview(UUID token, boolean update, List<Item> rows) {
    public enum Action { CREATE, UPDATE, SKIP, INVALID }
    public record Item(long number, String registration, String name, Action action, Long target,
                       Instant previousUpdate, String field, String message) {}

    public long count(String action) {
        return rows.stream().filter(r -> r.action().name().equals(action)).count();
    }
    public List<Item> sample() {
        return rows.stream().sorted(Comparator.comparing(r -> r.action()!=Action.INVALID)).limit(30).toList();
    }
}
