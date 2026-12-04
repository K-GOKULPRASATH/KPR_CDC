package com.kpr.pip.analytics.dto.response;

import com.kpr.pip.analytics.entity.ReadinessBand;

public record BandDistributionDto(
    ReadinessBand band,
    long count,
    double percentage
) {
}
