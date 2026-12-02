package com.kpr.pip.aptitude.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record BulkImportQuestionsRequest(
    @NotEmpty(message = "At least one question is required")
    @Size(max = 100, message = "Cannot import more than 100 questions at once")
    List<@Valid CreateQuestionRequest> questions
) {
}
