package com.example.conservazione.dto;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * Stable, framework-agnostic pagination envelope.
 *
 * <p>We deliberately avoid serializing Spring's {@code PageImpl} directly: its JSON shape is
 * not part of Spring's API contract and changes between versions. This wrapper gives the API
 * a predictable contract.</p>
 */
public record PagedResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {
    public static <T> PagedResponse<T> from(Page<T> page) {
        return new PagedResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast()
        );
    }
}
