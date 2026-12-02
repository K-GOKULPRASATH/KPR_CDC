package com.kpr.pip.aptitude.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record AssignCandidatesRequest(
    @NotEmpty(message = "At least one student email is required")
    @Size(max = 500, message = "Cannot assign more than 500 emails in one request")
    List<@Email(message = "Each entry must be a valid email address") @NotBlank String> emails
) {
}
