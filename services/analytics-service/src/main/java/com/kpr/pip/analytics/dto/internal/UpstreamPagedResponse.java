package com.kpr.pip.analytics.dto.internal;

import java.util.List;

public record UpstreamPagedResponse<T>(
    List<T> content,
    int page,
    int size,
    long totalElements,
    int totalPages
) {
}
