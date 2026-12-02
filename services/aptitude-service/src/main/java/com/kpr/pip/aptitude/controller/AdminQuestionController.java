package com.kpr.pip.aptitude.controller;

import com.kpr.pip.aptitude.dto.request.BulkImportQuestionsRequest;
import com.kpr.pip.aptitude.dto.request.CreateQuestionRequest;
import com.kpr.pip.aptitude.dto.request.UpdateQuestionRequest;
import com.kpr.pip.aptitude.dto.response.AdminQuestionResponse;
import com.kpr.pip.aptitude.dto.response.BulkImportResponse;
import com.kpr.pip.aptitude.dto.response.PagedResponse;
import com.kpr.pip.aptitude.entity.Difficulty;
import com.kpr.pip.aptitude.entity.QuestionCategory;
import com.kpr.pip.aptitude.security.AptitudeUserPrincipal;
import com.kpr.pip.aptitude.service.QuestionBankService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/aptitude/admin/questions")
@PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
public class AdminQuestionController {

    private final QuestionBankService questionBankService;

    public AdminQuestionController(QuestionBankService questionBankService) {
        this.questionBankService = questionBankService;
    }

    @PostMapping
    public ResponseEntity<AdminQuestionResponse> createQuestion(
        @Valid @RequestBody CreateQuestionRequest request,
        @AuthenticationPrincipal AptitudeUserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(questionBankService.createQuestion(request, principal));
    }

    @GetMapping
    public ResponseEntity<PagedResponse<AdminQuestionResponse>> listQuestions(
        @RequestParam(required = false) QuestionCategory category,
        @RequestParam(required = false) Difficulty difficulty,
        @RequestParam(defaultValue = "true") Boolean active,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(questionBankService.listQuestions(category, difficulty, active, page, size));
    }

    @PutMapping("/{questionId}")
    public ResponseEntity<AdminQuestionResponse> updateQuestion(
        @PathVariable UUID questionId,
        @Valid @RequestBody UpdateQuestionRequest request
    ) {
        return ResponseEntity.ok(questionBankService.updateQuestion(questionId, request));
    }

    @DeleteMapping("/{questionId}")
    public ResponseEntity<Void> deleteQuestion(@PathVariable UUID questionId) {
        questionBankService.deleteQuestion(questionId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/bulk")
    public ResponseEntity<BulkImportResponse> bulkImport(
        @Valid @RequestBody BulkImportQuestionsRequest request,
        @AuthenticationPrincipal AptitudeUserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(questionBankService.bulkImport(request, principal));
    }
}
