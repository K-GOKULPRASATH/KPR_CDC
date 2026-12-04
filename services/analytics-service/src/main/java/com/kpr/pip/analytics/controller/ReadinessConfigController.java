package com.kpr.pip.analytics.controller;

import com.kpr.pip.analytics.dto.request.UpsertReadinessConfigRequest;
import com.kpr.pip.analytics.dto.response.ReadinessConfigResponse;
import com.kpr.pip.analytics.security.AnalyticsUserPrincipal;
import com.kpr.pip.analytics.service.ReadinessCalculationService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics/config/readiness")
@PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
public class ReadinessConfigController {

    private final ReadinessCalculationService readinessCalculationService;

    public ReadinessConfigController(ReadinessCalculationService readinessCalculationService) {
        this.readinessCalculationService = readinessCalculationService;
    }

    @GetMapping
    public ResponseEntity<List<ReadinessConfigResponse>> listConfigs() {
        return ResponseEntity.ok(readinessCalculationService.listConfigs());
    }

    @PutMapping
    public ResponseEntity<ReadinessConfigResponse> upsertConfig(
        @Valid @RequestBody UpsertReadinessConfigRequest request,
        @AuthenticationPrincipal AnalyticsUserPrincipal principal
    ) {
        return ResponseEntity.ok(readinessCalculationService.upsertConfig(request, principal));
    }
}
