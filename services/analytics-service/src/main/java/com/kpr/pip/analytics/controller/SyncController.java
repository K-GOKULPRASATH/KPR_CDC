package com.kpr.pip.analytics.controller;

import com.kpr.pip.analytics.dto.response.SyncStatusResponse;
import com.kpr.pip.analytics.security.AnalyticsUserPrincipal;
import com.kpr.pip.analytics.service.SyncOrchestrationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics/sync")
@PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
public class SyncController {

    private final SyncOrchestrationService syncOrchestrationService;

    public SyncController(SyncOrchestrationService syncOrchestrationService) {
        this.syncOrchestrationService = syncOrchestrationService;
    }

    @GetMapping("/status")
    public ResponseEntity<SyncStatusResponse> getSyncStatus() {
        return ResponseEntity.ok(syncOrchestrationService.getSyncStatus());
    }

    @PostMapping
    public ResponseEntity<SyncStatusResponse> triggerSync(
        @AuthenticationPrincipal AnalyticsUserPrincipal principal,
        @RequestParam(defaultValue = "false") boolean force
    ) {
        return ResponseEntity.ok(syncOrchestrationService.triggerManualSync(principal, force));
    }
}
