package com.kpr.pip.analytics.dto.request;

import com.kpr.pip.analytics.entity.ShortlistStage;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateShortlistStageRequest(
    @NotNull(message = "Shortlist stage is required.")
    ShortlistStage stage,

    @Size(max = 500, message = "Reviewer notes must not exceed 500 characters.")
    String reviewerNotes
) {
}
