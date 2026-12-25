package com.campusconnect.userservice.common.api;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * One page of a list: the items, and what a client needs to show "page 2 of 7".
 *
 * <p>Our own shape instead of Spring's {@code Page}, whose JSON has many internal fields and may change
 * between Spring versions.
 */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {

    /** @param items the page's content, already turned into response DTOs */
    public static <T> PageResponse<T> of(List<T> items, Page<?> page) {
        return new PageResponse<>(items, page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
