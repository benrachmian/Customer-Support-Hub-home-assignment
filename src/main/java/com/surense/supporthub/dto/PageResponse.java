package com.surense.supporthub.dto;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * Spring's Page serialises to an unstable JSON shape that Boot warns about, and
 * it would leak Spring's internals into the API contract. This is the contract
 * we actually want to keep.
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }
}
