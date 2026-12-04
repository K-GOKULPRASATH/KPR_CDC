package com.kpr.pip.analytics.service;

import com.kpr.pip.analytics.dto.response.DriveShortlistEntryResponse;
import com.kpr.pip.analytics.entity.AuditAction;
import com.kpr.pip.analytics.entity.AuditResourceType;
import com.kpr.pip.analytics.entity.Cohort;
import com.kpr.pip.analytics.entity.CohortMember;
import com.kpr.pip.analytics.entity.ReadinessBand;
import com.kpr.pip.analytics.entity.ShortlistStage;
import com.kpr.pip.analytics.entity.StudentReadinessSnapshot;
import com.kpr.pip.analytics.exception.BusinessRuleException;
import com.kpr.pip.analytics.exception.ForbiddenOperationException;
import com.kpr.pip.analytics.exception.ResourceNotFoundException;
import com.kpr.pip.analytics.repository.CohortMemberRepository;
import com.kpr.pip.analytics.repository.CohortRepository;
import com.kpr.pip.analytics.repository.StudentReadinessSnapshotRepository;
import com.kpr.pip.analytics.security.AnalyticsUserPrincipal;
import jakarta.persistence.criteria.Predicate;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/**
 * Streams bounded, DDE-safe UTF-8 CSV exports without buffering full result sets in heap.
 */
@Service
public class CsvExportService {

    private static final int STREAM_CHUNK_SIZE = 250;

    private final AnalyticsProperties properties;
    private final StudentAnalyticsService studentAnalyticsService;
    private final StudentReadinessSnapshotRepository snapshotRepository;
    private final CohortRepository cohortRepository;
    private final CohortMemberRepository cohortMemberRepository;
    private final CohortService cohortService;
    private final PlacementDriveService placementDriveService;
    private final AuditLogService auditLogService;

    public CsvExportService(
        AnalyticsProperties properties,
        StudentAnalyticsService studentAnalyticsService,
        StudentReadinessSnapshotRepository snapshotRepository,
        CohortRepository cohortRepository,
        CohortMemberRepository cohortMemberRepository,
        CohortService cohortService,
        PlacementDriveService placementDriveService,
        AuditLogService auditLogService
    ) {
        this.properties = properties;
        this.studentAnalyticsService = studentAnalyticsService;
        this.snapshotRepository = snapshotRepository;
        this.cohortRepository = cohortRepository;
        this.cohortMemberRepository = cohortMemberRepository;
        this.cohortService = cohortService;
        this.placementDriveService = placementDriveService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public StreamingResponseBody exportReadinessCsv(
        AnalyticsUserPrincipal principal,
        String requestedDepartment,
        Integer passingYear,
        ReadinessBand readinessBand,
        UUID cohortId
    ) {
        String scopedDept = studentAnalyticsService.resolveScopedDepartment(principal, requestedDepartment);
        Specification<StudentReadinessSnapshot> baseSpec = studentAnalyticsService.buildStudentSpecification(
            scopedDept,
            passingYear,
            readinessBand,
            null,
            null,
            null
        );

        Specification<StudentReadinessSnapshot> spec = baseSpec;
        if (cohortId != null) {
            Cohort cohort = cohortRepository.findById(cohortId)
                .orElseThrow(() -> new ResourceNotFoundException("COHORT_NOT_FOUND", "Cohort not found."));
            if (!principal.canAccessAllDepartments()
                && !cohort.getDepartment().equalsIgnoreCase("ALL")
                && !principal.canManageDepartment(cohort.getDepartment())) {
                throw new ForbiddenOperationException(
                    "DEPARTMENT_SCOPE_VIOLATION",
                    "Cannot export cohorts outside your department."
                );
            }
            List<UUID> cohortStudentIds = cohortService.resolveCohortSnapshots(cohort).stream()
                .map(StudentReadinessSnapshot::getStudentId)
                .toList();
            if (cohortStudentIds.isEmpty()) {
                auditExport(principal, "readiness.csv", 0, scopedDept, cohortId);
                return emptyReadinessCsvStream();
            }
            spec = baseSpec.and((root, query, cb) -> root.get("studentId").in(cohortStudentIds));
        }

        long totalRows = snapshotRepository.count(spec);
        if (totalRows > properties.getMaxExportRows()) {
            throw new BusinessRuleException(
                "EXPORT_ROW_LIMIT_EXCEEDED",
                "Export matches " + totalRows + " rows, exceeding max limit of " + properties.getMaxExportRows() + "."
            );
        }

        auditExport(principal, "readiness.csv", totalRows, scopedDept, cohortId);

        final Specification<StudentReadinessSnapshot> finalSpec = spec;
        return outputStream -> {
            try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8))) {
                writer.write(CsvSanitizer.formatRow(
                    "Student ID",
                    "Name",
                    "Email",
                    "Department",
                    "Passing Year",
                    "Designation",
                    "Active",
                    "Aptitude Attempts",
                    "Aptitude Avg %",
                    "Aptitude Best %",
                    "Proctoring Strikes",
                    "Proctoring Eliminations",
                    "Coding Problems Solved",
                    "Coding Avg Score %",
                    "Consistency Score",
                    "Overall Readiness Score",
                    "Readiness Band"
                ));

                int page = 0;
                Page<StudentReadinessSnapshot> chunk;
                do {
                    chunk = snapshotRepository.findAll(
                        finalSpec,
                        PageRequest.of(
                            page,
                            STREAM_CHUNK_SIZE,
                            Sort.by(Sort.Direction.DESC, "overallReadinessScore")
                                .and(Sort.by(Sort.Direction.ASC, "studentEmail"))
                        )
                    );
                    for (StudentReadinessSnapshot s : chunk.getContent()) {
                        writer.write(CsvSanitizer.formatRow(
                            s.getStudentId(),
                            s.getStudentName(),
                            s.getStudentEmail(),
                            s.getDepartment(),
                            s.getPassingYear() != null ? s.getPassingYear() : "",
                            s.getDesignation(),
                            s.isActive(),
                            s.getAptitudeAttemptsCount(),
                            s.getAptitudeAvgPercentage(),
                            s.getAptitudeBestPercentage(),
                            s.getAptitudeTotalStrikes(),
                            s.getAptitudeEliminatedCount(),
                            s.getCodingProblemsSolved(),
                            s.getCodingAvgScore(),
                            s.getConsistencyScore(),
                            s.getOverallReadinessScore(),
                            s.getReadinessBand()
                        ));
                    }
                    writer.flush();
                    page++;
                } while (chunk.hasNext());
            }
        };
    }

    @Transactional
    public StreamingResponseBody exportDriveShortlistCsv(
        UUID driveId,
        AnalyticsUserPrincipal principal,
        ShortlistStage stage,
        String requestedDepartment
    ) {
        var firstPage = placementDriveService.listShortlist(driveId, principal, stage, requestedDepartment, 0, 1);
        long totalRows = firstPage.totalElements();
        if (totalRows > properties.getMaxExportRows()) {
            throw new BusinessRuleException(
                "EXPORT_ROW_LIMIT_EXCEEDED",
                "Drive shortlist export matches " + totalRows + " rows, exceeding max limit of " + properties.getMaxExportRows() + "."
            );
        }

        auditLogService.record(
            principal,
            AuditAction.CSV_EXPORTED,
            AuditResourceType.EXPORT,
            "drive-" + driveId,
            Map.of(
                "exportType", "drive_shortlist",
                "driveId", driveId.toString(),
                "rowCount", totalRows
            )
        );

        return outputStream -> {
            try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8))) {
                writer.write(CsvSanitizer.formatRow(
                    "Drive ID",
                    "Student ID",
                    "Name",
                    "Email",
                    "Department",
                    "Passing Year",
                    "Designation",
                    "Stage",
                    "Eligibility Matched",
                    "Readiness Score (Eval)",
                    "Aptitude Avg % (Eval)",
                    "Coding Solved (Eval)",
                    "Current Readiness Score",
                    "Current Band",
                    "Reviewer Notes"
                ));

                int page = 0;
                int totalPages;
                do {
                    var chunk = placementDriveService.listShortlist(
                        driveId,
                        principal,
                        stage,
                        requestedDepartment,
                        page,
                        Math.min(100, STREAM_CHUNK_SIZE)
                    );
                    for (DriveShortlistEntryResponse row : chunk.content()) {
                        writer.write(CsvSanitizer.formatRow(
                            row.driveId(),
                            row.studentId(),
                            row.studentName(),
                            row.studentEmail(),
                            row.department(),
                            row.passingYear() != null ? row.passingYear() : "",
                            row.designation(),
                            row.stage(),
                            row.eligibilityMatched(),
                            row.readinessScoreAtEval(),
                            row.aptitudeAvgAtEval(),
                            row.codingSolvedAtEval(),
                            row.currentReadinessScore(),
                            row.currentReadinessBand(),
                            row.reviewerNotes() != null ? row.reviewerNotes() : ""
                        ));
                    }
                    writer.flush();
                    totalPages = chunk.totalPages();
                    page++;
                } while (page < totalPages);
            }
        };
    }

    private void auditExport(
        AnalyticsUserPrincipal principal,
        String resourceId,
        long rowCount,
        String scopedDept,
        UUID cohortId
    ) {
        auditLogService.record(
            principal,
            AuditAction.CSV_EXPORTED,
            AuditResourceType.EXPORT,
            resourceId,
            Map.of(
                "rowCount", rowCount,
                "department", scopedDept != null ? scopedDept : "ALL",
                "cohortId", cohortId != null ? cohortId.toString() : "NONE"
            )
        );
    }

    private static StreamingResponseBody emptyReadinessCsvStream() {
        return outputStream -> {
            try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8))) {
                writer.write(CsvSanitizer.formatRow(
                    "Student ID",
                    "Name",
                    "Email",
                    "Department",
                    "Passing Year",
                    "Designation",
                    "Active",
                    "Aptitude Attempts",
                    "Aptitude Avg %",
                    "Aptitude Best %",
                    "Proctoring Strikes",
                    "Proctoring Eliminations",
                    "Coding Problems Solved",
                    "Coding Avg Score %",
                    "Consistency Score",
                    "Overall Readiness Score",
                    "Readiness Band"
                ));
                writer.flush();
            }
        };
    }
}
