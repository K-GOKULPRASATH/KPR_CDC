package com.kpr.pip.analytics.controller;

import com.kpr.pip.analytics.dto.request.CreatePlacementDriveRequest;
import com.kpr.pip.analytics.dto.request.UpdatePlacementDriveRequest;
import com.kpr.pip.analytics.dto.request.UpdateShortlistStageRequest;
import com.kpr.pip.analytics.dto.response.DriveShortlistEntryResponse;
import com.kpr.pip.analytics.dto.response.DriveShortlistGenerationResponse;
import com.kpr.pip.analytics.dto.response.PagedResponse;
import com.kpr.pip.analytics.dto.response.PlacementDriveDetailResponse;
import com.kpr.pip.analytics.dto.response.PlacementDriveSummaryResponse;
import com.kpr.pip.analytics.entity.DriveStatus;
import com.kpr.pip.analytics.entity.ShortlistStage;
import com.kpr.pip.analytics.security.AnalyticsUserPrincipal;
import com.kpr.pip.analytics.service.PlacementDriveService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics/drives")
@PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
public class PlacementDriveController {

    private final PlacementDriveService placementDriveService;

    public PlacementDriveController(PlacementDriveService placementDriveService) {
        this.placementDriveService = placementDriveService;
    }

    @PostMapping
    public ResponseEntity<PlacementDriveDetailResponse> createDrive(
        @Valid @RequestBody CreatePlacementDriveRequest request,
        @AuthenticationPrincipal AnalyticsUserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(placementDriveService.createDrive(request, principal));
    }

    @GetMapping
    public ResponseEntity<PagedResponse<PlacementDriveSummaryResponse>> listDrives(
        @AuthenticationPrincipal AnalyticsUserPrincipal principal,
        @RequestParam(required = false) DriveStatus status,
        @RequestParam(required = false) Integer targetPassingYear,
        @RequestParam(required = false) String department,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(placementDriveService.listDrives(
            principal,
            status,
            targetPassingYear,
            department,
            page,
            size
        ));
    }

    @GetMapping("/{driveId}")
    public ResponseEntity<PlacementDriveDetailResponse> getDrive(
        @PathVariable UUID driveId,
        @AuthenticationPrincipal AnalyticsUserPrincipal principal
    ) {
        return ResponseEntity.ok(placementDriveService.getDrive(driveId, principal));
    }

    @PutMapping("/{driveId}")
    public ResponseEntity<PlacementDriveDetailResponse> updateDrive(
        @PathVariable UUID driveId,
        @Valid @RequestBody UpdatePlacementDriveRequest request,
        @AuthenticationPrincipal AnalyticsUserPrincipal principal
    ) {
        return ResponseEntity.ok(placementDriveService.updateDrive(driveId, request, principal));
    }

    @PostMapping("/{driveId}/shortlists/generate")
    public ResponseEntity<DriveShortlistGenerationResponse> generateShortlist(
        @PathVariable UUID driveId,
        @AuthenticationPrincipal AnalyticsUserPrincipal principal
    ) {
        return ResponseEntity.ok(placementDriveService.generateShortlist(driveId, principal));
    }

    @GetMapping("/{driveId}/shortlists")
    public ResponseEntity<PagedResponse<DriveShortlistEntryResponse>> listShortlist(
        @PathVariable UUID driveId,
        @AuthenticationPrincipal AnalyticsUserPrincipal principal,
        @RequestParam(required = false) ShortlistStage stage,
        @RequestParam(required = false) String department,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(placementDriveService.listShortlist(
            driveId,
            principal,
            stage,
            department,
            page,
            size
        ));
    }

    @PatchMapping("/{driveId}/shortlists/{studentId}")
    public ResponseEntity<DriveShortlistEntryResponse> updateShortlistStage(
        @PathVariable UUID driveId,
        @PathVariable UUID studentId,
        @Valid @RequestBody UpdateShortlistStageRequest request,
        @AuthenticationPrincipal AnalyticsUserPrincipal principal
    ) {
        return ResponseEntity.ok(
            placementDriveService.updateShortlistStage(driveId, studentId, request, principal)
        );
    }
}
