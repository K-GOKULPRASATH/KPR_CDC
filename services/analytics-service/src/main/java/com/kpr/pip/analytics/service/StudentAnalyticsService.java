package com.kpr.pip.analytics.service;

import com.kpr.pip.analytics.dto.response.AnalyticsOverviewResponse;
import com.kpr.pip.analytics.dto.response.BandDistributionDto;
import com.kpr.pip.analytics.dto.response.CohortBenchmarksDto;
import com.kpr.pip.analytics.dto.response.DepartmentBreakdownDto;
import com.kpr.pip.analytics.dto.response.PagedResponse;
import com.kpr.pip.analytics.dto.response.ReadinessConfigResponse;
import com.kpr.pip.analytics.dto.response.StudentAptitudeAttemptItem;
import com.kpr.pip.analytics.dto.response.StudentCodingSubmissionItem;
import com.kpr.pip.analytics.dto.response.StudentCohortMembershipItem;
import com.kpr.pip.analytics.dto.response.StudentDriveStatusResponse;
import com.kpr.pip.analytics.dto.response.StudentReadinessDetailResponse;
import com.kpr.pip.analytics.dto.response.StudentReadinessSummaryResponse;
import com.kpr.pip.analytics.dto.response.StudentSelfReadinessResponse;
import com.kpr.pip.analytics.entity.Cohort;
import com.kpr.pip.analytics.entity.CohortMember;
import com.kpr.pip.analytics.entity.DriveShortlist;
import com.kpr.pip.analytics.entity.PlacementDrive;
import com.kpr.pip.analytics.entity.ReadinessBand;
import com.kpr.pip.analytics.entity.Role;
import com.kpr.pip.analytics.entity.StudentReadinessSnapshot;
import com.kpr.pip.analytics.entity.SyncedAptitudeAttempt;
import com.kpr.pip.analytics.entity.SyncedCodingSubmission;
import com.kpr.pip.analytics.exception.ForbiddenOperationException;
import com.kpr.pip.analytics.exception.ResourceNotFoundException;
import com.kpr.pip.analytics.repository.CohortMemberRepository;
import com.kpr.pip.analytics.repository.CohortRepository;
import com.kpr.pip.analytics.repository.DriveShortlistRepository;
import com.kpr.pip.analytics.repository.PlacementDriveRepository;
import com.kpr.pip.analytics.repository.StudentReadinessSnapshotRepository;
import com.kpr.pip.analytics.repository.SyncedAptitudeAttemptRepository;
import com.kpr.pip.analytics.repository.SyncedCodingSubmissionRepository;
import com.kpr.pip.analytics.security.AnalyticsUserPrincipal;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Provides student self-service readiness views (zero peer PII) and designation-scoped staff/admin analytics.
 */
@Service
public class StudentAnalyticsService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
        "overallReadinessScore",
        "aptitudeAvgPercentage",
        "codingProblemsSolved",
        "studentName",
        "lastActivityAt"
    );

    private final StudentReadinessSnapshotRepository snapshotRepository;
    private final SyncedAptitudeAttemptRepository attemptRepository;
    private final SyncedCodingSubmissionRepository submissionRepository;
    private final CohortMemberRepository cohortMemberRepository;
    private final CohortRepository cohortRepository;
    private final PlacementDriveRepository driveRepository;
    private final DriveShortlistRepository shortlistRepository;
    private final ReadinessCalculationService readinessCalculationService;
    private final SyncOrchestrationService syncOrchestrationService;

    public StudentAnalyticsService(
        StudentReadinessSnapshotRepository snapshotRepository,
        SyncedAptitudeAttemptRepository attemptRepository,
        SyncedCodingSubmissionRepository submissionRepository,
        CohortMemberRepository cohortMemberRepository,
        CohortRepository cohortRepository,
        PlacementDriveRepository driveRepository,
        DriveShortlistRepository shortlistRepository,
        ReadinessCalculationService readinessCalculationService,
        SyncOrchestrationService syncOrchestrationService
    ) {
        this.snapshotRepository = snapshotRepository;
        this.attemptRepository = attemptRepository;
        this.submissionRepository = submissionRepository;
        this.cohortMemberRepository = cohortMemberRepository;
        this.cohortRepository = cohortRepository;
        this.driveRepository = driveRepository;
        this.shortlistRepository = shortlistRepository;
        this.readinessCalculationService = readinessCalculationService;
        this.syncOrchestrationService = syncOrchestrationService;
    }

    @Transactional(readOnly = true)
    public StudentSelfReadinessResponse getMyReadiness(AnalyticsUserPrincipal principal) {
        if (principal.getRole() != Role.STUDENT) {
            throw new ForbiddenOperationException(
                "ACCESS_DENIED",
                "Self-service readiness endpoint is restricted to students."
            );
        }

        StudentReadinessSnapshot snapshot = snapshotRepository.findById(principal.getId()).orElse(null);
        StudentReadinessSummaryResponse profile = snapshot != null
            ? toSummaryResponse(snapshot)
            : emptyStudentSummary(principal);

        String dept = snapshot != null ? snapshot.getDepartment() : principal.getDepartment();
        Integer year = snapshot != null ? snapshot.getPassingYear() : principal.getPassingYear();

        List<StudentReadinessSnapshot> cohortPeers = year != null
            ? snapshotRepository.findByDepartmentAndPassingYearAndActiveTrue(dept, year)
            : snapshotRepository.findByDepartmentAndActiveTrue(dept);

        CohortBenchmarksDto benchmarks = computeCohortBenchmarks(
            dept,
            year,
            profile.overallReadinessScore(),
            cohortPeers
        );
        ReadinessConfigResponse activeConfig = readinessCalculationService.resolveActiveConfigDto(dept, year);

        List<StudentAptitudeAttemptItem> recentAttempts = attemptRepository
            .findByStudentIdOrderByStartedAtDesc(principal.getId(), PageRequest.of(0, 10))
            .stream()
            .map(StudentAnalyticsService::toAttemptItem)
            .toList();

        List<StudentCodingSubmissionItem> recentSubmissions = submissionRepository
            .findByStudentIdOrderBySubmittedAtDesc(principal.getId(), PageRequest.of(0, 10))
            .stream()
            .map(StudentAnalyticsService::toSubmissionItem)
            .toList();

        return new StudentSelfReadinessResponse(
            profile,
            benchmarks,
            activeConfig,
            recentAttempts,
            recentSubmissions,
            syncOrchestrationService.buildDataFreshness()
        );
    }

    @Transactional(readOnly = true)
    public AnalyticsOverviewResponse getOverview(
        AnalyticsUserPrincipal principal,
        String requestedDepartment,
        Integer passingYear
    ) {
        String scopedDept = resolveScopedDepartment(principal, requestedDepartment);
        Specification<StudentReadinessSnapshot> spec = buildStudentSpecification(
            scopedDept,
            passingYear,
            null,
            null,
            null,
            null
        );
        List<StudentReadinessSnapshot> rows = snapshotRepository.findAll(spec);

        long total = rows.size();
        long active = rows.stream().filter(StudentReadinessSnapshot::isActive).count();
        long ready = rows.stream().filter(r -> r.getReadinessBand() == ReadinessBand.READY).count();
        long developing = rows.stream().filter(r -> r.getReadinessBand() == ReadinessBand.DEVELOPING).count();
        long atRisk = rows.stream().filter(r -> r.getReadinessBand() == ReadinessBand.AT_RISK).count();

        BigDecimal avgReadiness = averageOf(rows.stream().map(StudentReadinessSnapshot::getOverallReadinessScore).toList());
        BigDecimal avgAptitude = averageOf(rows.stream().map(StudentReadinessSnapshot::getAptitudeAvgPercentage).toList());
        BigDecimal avgCodingSolved = averageIntOf(rows.stream().map(StudentReadinessSnapshot::getCodingProblemsSolved).toList());

        Map<String, List<StudentReadinessSnapshot>> byDept = new LinkedHashMap<>();
        for (StudentReadinessSnapshot row : rows) {
            byDept.computeIfAbsent(row.getDepartment(), ignored -> new ArrayList<>()).add(row);
        }

        List<DepartmentBreakdownDto> deptBreakdown = byDept.entrySet().stream()
            .sorted(Map.Entry.comparingByKey())
            .map(entry -> {
                List<StudentReadinessSnapshot> group = entry.getValue();
                return new DepartmentBreakdownDto(
                    entry.getKey(),
                    group.size(),
                    group.stream().filter(r -> r.getReadinessBand() == ReadinessBand.READY).count(),
                    group.stream().filter(r -> r.getReadinessBand() == ReadinessBand.DEVELOPING).count(),
                    group.stream().filter(r -> r.getReadinessBand() == ReadinessBand.AT_RISK).count(),
                    averageOf(group.stream().map(StudentReadinessSnapshot::getOverallReadinessScore).toList()),
                    averageOf(group.stream().map(StudentReadinessSnapshot::getAptitudeAvgPercentage).toList()),
                    averageIntOf(group.stream().map(StudentReadinessSnapshot::getCodingProblemsSolved).toList())
                );
            })
            .toList();

        List<BandDistributionDto> bandDist = List.of(
            toBandDto(ReadinessBand.READY, ready, total),
            toBandDto(ReadinessBand.DEVELOPING, developing, total),
            toBandDto(ReadinessBand.AT_RISK, atRisk, total)
        );

        return new AnalyticsOverviewResponse(
            scopedDept != null ? scopedDept : "ALL",
            passingYear,
            total,
            active,
            ready,
            developing,
            atRisk,
            avgReadiness,
            avgAptitude,
            avgCodingSolved,
            deptBreakdown,
            bandDist,
            syncOrchestrationService.buildDataFreshness()
        );
    }

    @Transactional(readOnly = true)
    public PagedResponse<StudentReadinessSummaryResponse> listStudents(
        AnalyticsUserPrincipal principal,
        String requestedDepartment,
        Integer passingYear,
        ReadinessBand readinessBand,
        BigDecimal minScore,
        BigDecimal maxScore,
        String search,
        String sortBy,
        String sortDir,
        int page,
        int size
    ) {
        if (minScore != null && maxScore != null && minScore.compareTo(maxScore) > 0) {
            throw new IllegalArgumentException("minScore cannot exceed maxScore.");
        }
        String scopedDept = resolveScopedDepartment(principal, requestedDepartment);
        String resolvedSortField = (sortBy != null && ALLOWED_SORT_FIELDS.contains(sortBy))
            ? sortBy
            : "overallReadinessScore";
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(
            Math.max(0, page),
            Math.min(100, Math.max(1, size)),
            Sort.by(direction, resolvedSortField).and(Sort.by(Sort.Direction.ASC, "studentEmail"))
        );

        Specification<StudentReadinessSnapshot> spec = buildStudentSpecification(
            scopedDept,
            passingYear,
            readinessBand,
            minScore,
            maxScore,
            search
        );
        Page<StudentReadinessSnapshot> results = snapshotRepository.findAll(spec, pageable);
        return PagedResponse.from(results.map(StudentAnalyticsService::toSummaryResponse));
    }

    @Transactional(readOnly = true)
    public StudentReadinessDetailResponse getStudentDetail(AnalyticsUserPrincipal principal, UUID studentId) {
        StudentReadinessSnapshot snapshot = snapshotRepository.findById(studentId)
            .orElseThrow(() -> new ResourceNotFoundException("STUDENT_NOT_FOUND", "Student readiness record not found."));

        if (!principal.canManageDepartment(snapshot.getDepartment())) {
            throw new ForbiddenOperationException(
                "DEPARTMENT_SCOPE_VIOLATION",
                "Department staff can only inspect students within their own department."
            );
        }

        List<StudentAptitudeAttemptItem> attempts = attemptRepository
            .findByStudentIdOrderByStartedAtDesc(studentId, PageRequest.of(0, 20))
            .stream()
            .map(StudentAnalyticsService::toAttemptItem)
            .toList();

        List<StudentCodingSubmissionItem> submissions = submissionRepository
            .findByStudentIdOrderBySubmittedAtDesc(studentId, PageRequest.of(0, 20))
            .stream()
            .map(StudentAnalyticsService::toSubmissionItem)
            .toList();

        List<CohortMember> memberships = cohortMemberRepository.findByStudentId(studentId);
        Map<UUID, Cohort> cohortMap = new LinkedHashMap<>();
        if (!memberships.isEmpty()) {
            cohortRepository.findAllById(memberships.stream().map(CohortMember::getCohortId).toList())
                .forEach(c -> cohortMap.put(c.getId(), c));
        }
        List<StudentCohortMembershipItem> cohorts = memberships.stream()
            .map(m -> {
                Cohort c = cohortMap.get(m.getCohortId());
                return c == null ? null : new StudentCohortMembershipItem(
                    c.getId(),
                    c.getName(),
                    c.getCohortType(),
                    c.getDepartment(),
                    c.getTargetPassingYear(),
                    m.getAddedAt()
                );
            })
            .filter(java.util.Objects::nonNull)
            .toList();

        List<DriveShortlist> shortlists = shortlistRepository.findByStudentId(studentId);
        Map<UUID, PlacementDrive> driveMap = new LinkedHashMap<>();
        if (!shortlists.isEmpty()) {
            driveRepository.findAllById(shortlists.stream().map(DriveShortlist::getDriveId).toList())
                .forEach(d -> driveMap.put(d.getId(), d));
        }
        List<StudentDriveStatusResponse> drives = shortlists.stream()
            .map(sl -> {
                PlacementDrive drive = driveMap.get(sl.getDriveId());
                if (drive == null) {
                    return null;
                }
                return new StudentDriveStatusResponse(
                    drive.getId(),
                    drive.getCompanyName(),
                    drive.getRoleTitle(),
                    drive.getDescription(),
                    drive.getDriveDate(),
                    drive.getEligibleDepartments(),
                    drive.getTargetPassingYear(),
                    drive.getMinReadinessScore(),
                    drive.getMinAptitudePercentage(),
                    drive.getMinCodingSolved(),
                    drive.getMaxProctoringStrikes(),
                    drive.isExcludeEliminated(),
                    drive.getStatus(),
                    sl.isEligibilityMatched(),
                    sl.getStage(),
                    sl.getReviewerNotes()
                );
            })
            .filter(java.util.Objects::nonNull)
            .sorted(Comparator.comparing(StudentDriveStatusResponse::companyName))
            .toList();

        return new StudentReadinessDetailResponse(
            toSummaryResponse(snapshot),
            attempts,
            submissions,
            cohorts,
            drives
        );
    }

    public String resolveScopedDepartment(AnalyticsUserPrincipal principal, String requestedDepartment) {
        if (principal.getRole() == Role.STUDENT) {
            throw new ForbiddenOperationException(
                "ACCESS_DENIED",
                "Students cannot access department or institution-wide analytics."
            );
        }
        if (principal.isDepartmentScopedStaff()) {
            if (requestedDepartment != null && !requestedDepartment.isBlank()) {
                if (requestedDepartment.trim().equalsIgnoreCase("ALL")
                    || !principal.canManageDepartment(requestedDepartment)) {
                    throw new ForbiddenOperationException(
                        "DEPARTMENT_SCOPE_VIOLATION",
                        "Department staff are restricted to their assigned department (" + principal.getDepartment() + ")."
                    );
                }
            }
            return principal.getDepartment();
        }
        if (requestedDepartment == null || requestedDepartment.isBlank()
            || requestedDepartment.trim().equalsIgnoreCase("ALL")) {
            return null;
        }
        return requestedDepartment.trim();
    }

    public Specification<StudentReadinessSnapshot> buildStudentSpecification(
        String department,
        Integer passingYear,
        ReadinessBand readinessBand,
        BigDecimal minScore,
        BigDecimal maxScore,
        String search
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (department != null && !department.isBlank() && !department.equalsIgnoreCase("ALL")) {
                predicates.add(cb.equal(cb.lower(root.get("department")), department.trim().toLowerCase(Locale.ROOT)));
            }
            if (passingYear != null) {
                predicates.add(cb.equal(root.get("passingYear"), passingYear));
            }
            if (readinessBand != null) {
                predicates.add(cb.equal(root.get("readinessBand"), readinessBand));
            }
            if (minScore != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("overallReadinessScore"), minScore));
            }
            if (maxScore != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("overallReadinessScore"), maxScore));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                    cb.like(cb.lower(root.get("studentName")), pattern),
                    cb.like(cb.lower(root.get("studentEmail")), pattern)
                ));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private CohortBenchmarksDto computeCohortBenchmarks(
        String dept,
        Integer year,
        BigDecimal studentScore,
        List<StudentReadinessSnapshot> peers
    ) {
        int cohortSize = peers.size();
        if (cohortSize == 0) {
            return new CohortBenchmarksDto(
                dept,
                year,
                0,
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                0,
                0,
                0
            );
        }

        long atOrBelow = peers.stream()
            .filter(p -> p.getOverallReadinessScore().compareTo(studentScore) <= 0)
            .count();
        BigDecimal percentile = BigDecimal.valueOf((atOrBelow * 100.0) / cohortSize)
            .setScale(2, RoundingMode.HALF_UP);

        long readyCount = peers.stream().filter(p -> p.getReadinessBand() == ReadinessBand.READY).count();
        long developingCount = peers.stream().filter(p -> p.getReadinessBand() == ReadinessBand.DEVELOPING).count();
        long atRiskCount = peers.stream().filter(p -> p.getReadinessBand() == ReadinessBand.AT_RISK).count();

        return new CohortBenchmarksDto(
            dept,
            year,
            cohortSize,
            averageOf(peers.stream().map(StudentReadinessSnapshot::getOverallReadinessScore).toList()),
            averageOf(peers.stream().map(StudentReadinessSnapshot::getAptitudeAvgPercentage).toList()),
            averageIntOf(peers.stream().map(StudentReadinessSnapshot::getCodingProblemsSolved).toList()),
            percentile,
            readyCount,
            developingCount,
            atRiskCount
        );
    }

    private static BandDistributionDto toBandDto(ReadinessBand band, long count, long total) {
        double pct = total > 0 ? Math.round((count * 10000.0) / total) / 100.0 : 0.0;
        return new BandDistributionDto(band, count, pct);
    }

    private static BigDecimal averageOf(List<BigDecimal> values) {
        if (values.isEmpty()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal val : values) {
            if (val != null) {
                sum = sum.add(val);
            }
        }
        return sum.divide(BigDecimal.valueOf(values.size()), 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal averageIntOf(List<Integer> values) {
        if (values.isEmpty()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        long sum = 0;
        for (Integer val : values) {
            if (val != null) {
                sum += val;
            }
        }
        return BigDecimal.valueOf(sum)
            .divide(BigDecimal.valueOf(values.size()), 2, RoundingMode.HALF_UP);
    }

    private static StudentReadinessSummaryResponse emptyStudentSummary(AnalyticsUserPrincipal principal) {
        return new StudentReadinessSummaryResponse(
            principal.getId(),
            principal.getEmail(),
            principal.getEmail(),
            principal.getDepartment(),
            principal.getPassingYear(),
            principal.getDesignation(),
            true,
            0, 0,
            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
            0, 0,
            0, 0, 0, 0, 0, 0, 0,
            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
            ReadinessBand.AT_RISK,
            null,
            null
        );
    }

    public static StudentReadinessSummaryResponse toSummaryResponse(StudentReadinessSnapshot s) {
        return new StudentReadinessSummaryResponse(
            s.getStudentId(),
            s.getStudentName(),
            s.getStudentEmail(),
            s.getDepartment(),
            s.getPassingYear(),
            s.getDesignation(),
            s.isActive(),
            s.getAptitudeAttemptsCount(),
            s.getAptitudePassedCount(),
            s.getAptitudeAvgPercentage(),
            s.getAptitudeBestPercentage(),
            s.getAptitudeTotalStrikes(),
            s.getAptitudeEliminatedCount(),
            s.getCodingSubmissionsCount(),
            s.getCodingAcceptedSubmissions(),
            s.getCodingProblemsAttempted(),
            s.getCodingProblemsSolved(),
            s.getCodingEasySolved(),
            s.getCodingMediumSolved(),
            s.getCodingHardSolved(),
            s.getCodingAvgScore(),
            s.getConsistencyScore(),
            s.getOverallReadinessScore(),
            s.getReadinessBand(),
            s.getLastActivityAt(),
            s.getComputedAt()
        );
    }

    private static StudentAptitudeAttemptItem toAttemptItem(SyncedAptitudeAttempt a) {
        return new StudentAptitudeAttemptItem(
            a.getAttemptId(),
            a.getTestId(),
            a.getTestTitle(),
            a.getStatus(),
            a.getRawScore(),
            a.getMaxScore(),
            a.getPercentage(),
            a.isPassed(),
            a.getStrikeCount(),
            a.getStartedAt(),
            a.getSubmittedAt()
        );
    }

    private static StudentCodingSubmissionItem toSubmissionItem(SyncedCodingSubmission s) {
        return new StudentCodingSubmissionItem(
            s.getSubmissionId(),
            s.getProblemId(),
            s.getProblemSlug(),
            s.getProblemTitle(),
            s.getDifficulty(),
            s.getLanguage(),
            s.getVerdict(),
            s.getPassedCases(),
            s.getTotalCases(),
            s.getScorePercentage(),
            s.getExecutionTimeMs(),
            s.getSubmittedAt()
        );
    }
}
