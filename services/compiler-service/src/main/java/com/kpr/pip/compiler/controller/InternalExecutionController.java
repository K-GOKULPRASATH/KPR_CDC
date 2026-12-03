package com.kpr.pip.compiler.controller;

import com.kpr.pip.compiler.dto.request.InternalExecuteRequest;
import com.kpr.pip.compiler.dto.response.InternalExecuteResponse;
import com.kpr.pip.compiler.service.CodingSubmissionService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Service-to-service sandbox execution endpoint protected strictly by {@code X-Internal-Api-Key}.
 */
@RestController
@RequestMapping("/api/v1/compiler/internal")
@PreAuthorize("hasRole('INTERNAL')")
public class InternalExecutionController {

    private final CodingSubmissionService submissionService;

    public InternalExecutionController(CodingSubmissionService submissionService) {
        this.submissionService = submissionService;
    }

    @PostMapping("/execute")
    public InternalExecuteResponse executeBatch(@Valid @RequestBody InternalExecuteRequest request) {
        return submissionService.executeInternalBatch(request);
    }
}
