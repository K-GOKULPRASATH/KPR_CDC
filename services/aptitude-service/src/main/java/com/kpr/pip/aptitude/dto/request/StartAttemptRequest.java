package com.kpr.pip.aptitude.dto.request;

import jakarta.validation.constraints.AssertTrue;

public record StartAttemptRequest(
    @AssertTrue(message = "Proctoring consent must be accepted before starting")
    boolean consentAccepted,

    boolean systemCheckPassed,

    boolean roomScanPassed
) {
}
