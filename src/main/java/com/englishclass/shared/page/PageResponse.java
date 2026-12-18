package com.englishclass.shared.page;

import java.util.List;

public record PageResponse<T>(List<T> items, int page, int size, long totalElements, int totalPages) {

    public static <T> PageResponse<T> of(List<T> all, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("pagination");
        }
        int from = Math.min(page * size, all.size());
        int to = Math.min(from + size, all.size());
        int pages = all.isEmpty() ? 0 : (int) Math.ceil(all.size() / (double) size);
        return new PageResponse<>(List.copyOf(all.subList(from, to)), page, size, all.size(), pages);
    }
}
