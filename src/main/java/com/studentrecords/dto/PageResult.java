package com.studentrecords.dto;

import java.util.ArrayList;
import java.util.List;

/** One page of results plus the metadata the pagination control needs. */
public record PageResult<T>(
        List<T> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        String sort,
        String direction) {

    public static <T> PageResult<T> of(List<T> items, int page, int size, long totalElements, String sort, String direction) {
        int totalPages = size <= 0 ? 0 : (int) ((totalElements + size - 1) / size);
        return new PageResult<>(List.copyOf(items), page, size, totalElements, totalPages, sort, direction);
    }

    public static <T> PageResult<T> empty(int page, int size, String sort, String direction) {
        return new PageResult<>(List.of(), page, size, 0, 0, sort, direction);
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public boolean hasPrevious() {
        return page > 1;
    }

    public boolean hasNext() {
        return page < totalPages;
    }

    public int previousPage() {
        return Math.max(1, page - 1);
    }

    public int nextPage() {
        return Math.max(1, Math.min(page + 1, totalPages));
    }

    public long firstRowNumber() {
        return totalElements == 0 ? 0 : (long) (page - 1) * size + 1;
    }

    public long lastRowNumber() {
        return Math.min((long) page * size, totalElements);
    }

    /** Up to five page numbers centred on the current page. */
    public List<Integer> pageWindow() {
        if (totalPages <= 0) {
            return List.of();
        }
        int start = Math.max(1, page - 2);
        int end = Math.min(totalPages, start + 4);
        start = Math.max(1, end - 4);
        List<Integer> window = new ArrayList<>();
        for (int i = start; i <= end; i++) {
            window.add(i);
        }
        return window;
    }
}
