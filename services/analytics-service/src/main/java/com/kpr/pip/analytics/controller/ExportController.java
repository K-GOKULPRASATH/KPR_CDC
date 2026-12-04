package com.kpr.pip.analytics.controller;

import com.kpr.pip.analytics.entity.ReadinessBand;
import com.kpr.pip.analytics.entity.ShortlistStage;
import com.kpr.pip.analytics.security.AnalyticsUserPrincipal;
import com.kpr.pip.analytics.service.CsvExportService;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
@RequestMapping("/api/v1/analytics/exports")
@PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
public class ExportController {

    private static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final CsvExportService csvExportService;

    public ExportController(CsvExportService csvExportService) {
        this.csvExportService = csvExportService;
    }

    @GetMapping(value = "/readiness.csv", produces = "text/csv; charset=utf-8")
    public ResponseEntity<StreamingResponseBody> exportReadiness(
        @AuthenticationPrincipal AnalyticsUserPrincipal principal,
        @RequestParam(required = false) String department,
        @RequestParam(required = false) Integer passingYear,
        @RequestParam(required = false) ReadinessBand readinessBand,
        @RequestParam(required = false) UUID cohortId
    ) {
        StreamingResponseBody stream = csvExportService.exportReadinessCsv(
            principal,
            department,
            passingYear,
            readinessBand,
            cohortId
        );
        return csvResponse("kpr-pip-readiness-report.csv", stream);
    }

    @GetMapping(value = "/drives/{driveId}/shortlist.csv", produces = "text/csv; charset=utf-8")
    public ResponseEntity<StreamingResponseBody> exportDriveShortlist(
        @PathVariable UUID driveId,
        @AuthenticationPrincipal AnalyticsUserPrincipal principal,
        @RequestParam(required = false) ShortlistStage stage,
        @RequestParam(required = false) String department
    ) {
        StreamingResponseBody stream = csvExportService.exportDriveShortlistCsv(
            driveId,
            principal,
            stage,
            department
        );
        String safeFilename = "kpr-pip-drive-" + driveId + "-shortlist.csv";
        return csvResponse(safeFilename, stream);
    }

    private ResponseEntity<StreamingResponseBody> csvResponse(String filename, StreamingResponseBody body) {
        return ResponseEntity.ok()
            .contentType(TEXT_CSV_UTF8)
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .header("X-Content-Type-Options", "nosniff")
            .body(body);
    }
}
