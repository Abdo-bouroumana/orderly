package net.bouroumana.ordermanagement.common.web;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * One page of a list, in the format of the API contract (section 1.5).
 * Spring's Page is never sent as JSON: its shape is an internal detail of Spring Data.
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}
