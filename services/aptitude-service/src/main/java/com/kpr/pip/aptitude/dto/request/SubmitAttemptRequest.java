package com.kpr.pip.aptitude.dto.request;

import jakarta.validation.Valid;
import java.util.List;

public record SubmitAttemptRequest(
    List<@Valid SaveAnswerRequest> finalAnswers
) {
}
