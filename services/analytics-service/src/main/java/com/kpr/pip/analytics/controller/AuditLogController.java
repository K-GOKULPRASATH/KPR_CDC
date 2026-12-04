package com.kpr.pip.analytics.controller;

import com.kpr.pip.analytics.dto.response.AnalyticsAuditLogResponse;
import com.kpr.pip.analytics.dto.response.PagedResponse;
import com.kpr.pip.analytics.entity.AuditAction;
import com.kpr.pip.analytics.security.AnalyticsUserPrincipal;
import com.kpr.pip.analytics.service.AuditLogService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics/audit-logs")
@PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
public class AuditLogController {

    private final AuditLogService auditLogService;

    public AuditLogController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<AnalyticsAuditLogResponse>> listAuditLogs(
        @AuthenticationPrincipal AnalyticsUserPrincipal principal,
        @RequestParam(required = false) AuditAction action,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(auditLogService.listAuditLogs(principal, action, page, size));
    }
}
