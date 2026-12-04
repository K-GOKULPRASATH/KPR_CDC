package com.kpr.pip.analytics.controller;

import com.kpr.pip.analytics.dto.response.PagedResponse;
import com.kpr.pip.analytics.dto.response.StudentDriveStatusResponse;
import com.kpr.pip.analytics.dto.response.StudentSelfReadinessResponse;
import com.kpr.pip.analytics.security.AnalyticsUserPrincipal;
import com.kpr.pip.analytics.service.PlacementDriveService;
import com.kpr.pip.analytics.service.StudentAnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics/me")
@PreAuthorize("hasRole('STUDENT')")
public class StudentAnalyticsController {

    private final StudentAnalyticsService studentAnalyticsService;
    private final PlacementDriveService placementDriveService;

    public StudentAnalyticsController(
        StudentAnalyticsService studentAnalyticsService,
        PlacementDriveService placementDriveService
    ) {
        this.studentAnalyticsService = studentAnalyticsService;
        this.placementDriveService = placementDriveService;
    }

    @GetMapping("/readiness")
    public ResponseEntity<StudentSelfReadinessResponse> getMyReadiness(
        @AuthenticationPrincipal AnalyticsUserPrincipal principal
    ) {
        return ResponseEntity.ok(studentAnalyticsService.getMyReadiness(principal));
    }

    @GetMapping("/drives")
    public ResponseEntity<PagedResponse<StudentDriveStatusResponse>> getMyDrives(
        @AuthenticationPrincipal AnalyticsUserPrincipal principal,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(placementDriveService.getMyDrives(principal, page, size));
    }
}
