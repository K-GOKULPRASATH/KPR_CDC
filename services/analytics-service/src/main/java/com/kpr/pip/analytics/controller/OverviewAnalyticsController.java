package com.kpr.pip.analytics.controller;

import com.kpr.pip.analytics.dto.response.AnalyticsOverviewResponse;
import com.kpr.pip.analytics.dto.response.PagedResponse;
import com.kpr.pip.analytics.dto.response.StudentReadinessDetailResponse;
import com.kpr.pip.analytics.dto.response.StudentReadinessSummaryResponse;
import com.kpr.pip.analytics.entity.ReadinessBand;
import com.kpr.pip.analytics.security.AnalyticsUserPrincipal;
import com.kpr.pip.analytics.service.StudentAnalyticsService;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics")
@PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
public class OverviewAnalyticsController {

    private final StudentAnalyticsService studentAnalyticsService;

    public OverviewAnalyticsController(StudentAnalyticsService studentAnalyticsService) {
        this.studentAnalyticsService = studentAnalyticsService;
    }

    @GetMapping("/overview")
    public ResponseEntity<AnalyticsOverviewResponse> getOverview(
        @AuthenticationPrincipal AnalyticsUserPrincipal principal,
        @RequestParam(required = false) String department,
        @RequestParam(required = false) Integer passingYear
    ) {
        return ResponseEntity.ok(studentAnalyticsService.getOverview(principal, department, passingYear));
    }

    @GetMapping("/students")
    public ResponseEntity<PagedResponse<StudentReadinessSummaryResponse>> listStudents(
        @AuthenticationPrincipal AnalyticsUserPrincipal principal,
        @RequestParam(required = false) String department,
        @RequestParam(required = false) Integer passingYear,
        @RequestParam(required = false) ReadinessBand readinessBand,
        @RequestParam(required = false) BigDecimal minScore,
        @RequestParam(required = false) BigDecimal maxScore,
        @RequestParam(required = false) String search,
        @RequestParam(defaultValue = "overallReadinessScore") String sortBy,
        @RequestParam(defaultValue = "desc") String sortDir,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(studentAnalyticsService.listStudents(
            principal,
            department,
            passingYear,
            readinessBand,
            minScore,
            maxScore,
            search,
            sortBy,
            sortDir,
            page,
            size
        ));
    }

    @GetMapping("/students/{studentId}")
    public ResponseEntity<StudentReadinessDetailResponse> getStudentDetail(
        @AuthenticationPrincipal AnalyticsUserPrincipal principal,
        @PathVariable UUID studentId
    ) {
        return ResponseEntity.ok(studentAnalyticsService.getStudentDetail(principal, studentId));
    }
}
