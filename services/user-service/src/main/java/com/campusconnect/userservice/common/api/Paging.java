package com.campusconnect.userservice.common.api;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/** Turns the {@code page} and {@code size} query parameters into a safe page request. */
public final class Paging {

    /** Nobody can ask for a million rows at once. */
    public static final int MAX_PAGE_SIZE = 100;

    private Paging() {
    }

    /** Pages start at 0. Out-of-range values are corrected instead of failing. */
    public static PageRequest of(int page, int size, Sort sort) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        return PageRequest.of(safePage, safeSize, sort);
    }
}
