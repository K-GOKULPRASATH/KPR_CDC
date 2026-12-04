package com.kpr.pip.analytics.service;

import com.kpr.pip.analytics.dto.request.CreatePlacementDriveRequest;
import com.kpr.pip.analytics.dto.request.UpdatePlacementDriveRequest;
import com.kpr.pip.analytics.dto.request.UpdateShortlistStageRequest;
import com.kpr.pip.analytics.dto.response.DriveShortlistEntryResponse;
import com.kpr.pip.analytics.dto.response.DriveShortlistGenerationResponse;
import com.kpr.pip.analytics.dto.response.PagedResponse;
import com.kpr.pip.analytics.dto.response.PlacementDriveDetailResponse;
import com.kpr.pip.analytics.dto.response.PlacementDriveSummaryResponse;
import com.kpr.pip.analytics.dto.response.StudentDriveStatusResponse;
import com.kpr.pip.analytics.entity.AuditAction;
import com.kpr.pip.analytics.entity.AuditResourceType;
import com.kpr.pip.analytics.entity.Cohort;
import com.kpr.pip.analytics.entity.DriveShortlist;
import com.kpr.pip.analytics.entity.DriveStatus;
import com.kpr.pip.analytics.entity.PlacementDrive;
import com.kpr.pip.analytics.entity.Role;
import com.kpr.pip.analytics.entity.ShortlistStage;
import com.kpr.pip.analytics.entity.StudentReadinessSnapshot;
import com.kpr.pip.analytics.exception.BusinessRuleException;
import com.kpr.pip.analytics.exception.ConflictException;
import com.kpr.pip.analytics.exception.ForbiddenOperationException;
import com.kpr.pip.analytics.exception.ResourceNotFoundException;
import com.kpr.pip.analytics.repository.CohortRepository;
import com.kpr.pip.analytics.repository.DriveShortlistRepository;
import com.kpr.pip.analytics.repository.PlacementDriveRepository;
import com.kpr.pip.analytics.repository.StudentReadinessSnapshotRepository;
import com.kpr.pip.analytics.security.AnalyticsUserPrincipal;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlacementDriveService {

    private final PlacementDriveRepository driveRepository;
    private final DriveShortlistRepository shortlistRepository;
    private final StudentReadinessSnapshotRepository snapshotRepository;
    private final CohortRepository cohortRepository;
    private final CohortService cohortService;
    private final StudentAnalyticsService studentAnalyticsService;
    private final AuditLogService auditLogService;

    public PlacementDriveService(
        PlacementDriveRepository driveRepository,
        DriveShortlistRepository shortlistRepository,
        StudentReadinessSnapshotRepository snapshotRepository,
        CohortRepository cohortRepository,
        CohortService cohortService,
        StudentAnalyticsService studentAnalyticsService,
        AuditLogService auditLogService
    ) {
        this.driveRepository = driveRepository;
        this.shortlistRepository = shortlistRepository;
        this.snapshotRepository = snapshotRepository;
        this.cohortRepository = cohortRepository;
        this.cohortService = cohortService;
        this.studentAnalyticsService = studentAnalyticsService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public PlacementDriveDetailResponse createDrive(
        CreatePlacementDriveRequest request,
        AnalyticsUserPrincipal principal
    ) {
        if (!principal.canManagePlacementDrives()) {
            throw new ForbiddenOperationException(
                "ACCESS_DENIED",
                "Only Placement Officers, Director of Placement, and Admins can create placement drives."
            );
        }
        if (request.cohortId() != null && !cohortRepository.existsById(request.cohortId())) {
            throw new ResourceNotFoundException("COHORT_NOT_FOUND", "Referenced cohort not found.");
        }

        PlacementDrive drive = new PlacementDrive();
        drive.setCompanyName(request.companyName().trim());
        drive.setRoleTitle(request.roleTitle().trim());
        drive.setDescription(request.description() != null ? request.description().trim() : null);
        drive.setDriveDate(request.driveDate());
        drive.setEligibleDepartments(normalizeDepartments(request.eligibleDepartments()));
        drive.setTargetPassingYear(request.targetPassingYear());
        drive.setMinReadinessScore(request.minReadinessScore());
        drive.setMinAptitudePercentage(request.minAptitudePercentage());
        drive.setMinCodingSolved(request.minCodingSolved());
        drive.setMaxProctoringStrikes(request.maxProctoringStrikes());
        drive.setExcludeEliminated(request.excludeEliminated());
        drive.setCohortId(request.cohortId());
        drive.setStatus(request.status() != null ? request.status() : DriveStatus.DRAFT);
        drive.setCreatedBy(principal.getId());

        PlacementDrive saved = driveRepository.save(drive);
        auditLogService.record(
            principal,
            AuditAction.DRIVE_CREATED,
            AuditResourceType.PLACEMENT_DRIVE,
            saved.getId().toString(),
            Map.of("company", saved.getCompanyName(), "roleTitle", saved.getRoleTitle(), "year", saved.getTargetPassingYear())
        );
        return toDetailResponse(saved);
    }

    @Transactional(readOnly = true)
    public PagedResponse<PlacementDriveSummaryResponse> listDrives(
        AnalyticsUserPrincipal principal,
        DriveStatus status,
        Integer targetPassingYear,
        String requestedDepartment,
        int page,
        int size
    ) {
        String scopedDept = studentAnalyticsService.resolveScopedDepartment(principal, requestedDepartment);
        Pageable pageable = PageRequest.of(
            Math.max(0, page),
            Math.min(100, Math.max(1, size)),
            Sort.by(Sort.Direction.DESC, "createdAt")
        );

        Specification<PlacementDrive> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (targetPassingYear != null) {
                predicates.add(cb.equal(root.get("targetPassingYear"), targetPassingYear));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        List<PlacementDrive> matched = driveRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "createdAt")).stream()
            .filter(d -> scopedDept == null || departmentMatchesDrive(d.getEligibleDepartments(), scopedDept))
            .toList();

        int fromIndex = Math.min(pageable.getPageNumber() * pageable.getPageSize(), matched.size());
        int toIndex = Math.min(fromIndex + pageable.getPageSize(), matched.size());
        List<PlacementDriveSummaryResponse> content = matched.subList(fromIndex, toIndex).stream()
            .map(d -> new PlacementDriveSummaryResponse(
                d.getId(),
                d.getCompanyName(),
                d.getRoleTitle(),
                d.getDriveDate(),
                d.getEligibleDepartments(),
                d.getTargetPassingYear(),
                d.getMinReadinessScore(),
                d.getMinAptitudePercentage(),
                d.getMinCodingSolved(),
                d.getMaxProctoringStrikes(),
                d.isExcludeEliminated(),
                d.getCohortId(),
                d.getStatus(),
                shortlistRepository.countByDriveId(d.getId()),
                d.getCreatedBy(),
                d.getCreatedAt(),
                d.getUpdatedAt()
            ))
            .toList();

        return PagedResponse.from(new PageImpl<>(content, pageable, matched.size()));
    }

    @Transactional(readOnly = true)
    public PlacementDriveDetailResponse getDrive(UUID driveId, AnalyticsUserPrincipal principal) {
        PlacementDrive drive = loadAccessibleDrive(driveId, principal);
        return toDetailResponse(drive);
    }

    @Transactional
    public PlacementDriveDetailResponse updateDrive(
        UUID driveId,
        UpdatePlacementDriveRequest request,
        AnalyticsUserPrincipal principal
    ) {
        if (!principal.canManagePlacementDrives()) {
            throw new ForbiddenOperationException(
                "ACCESS_DENIED",
                "Only Placement Officers, Director of Placement, and Admins can update placement drives."
            );
        }
        PlacementDrive drive = driveRepository.findById(driveId)
            .orElseThrow(() -> new ResourceNotFoundException("DRIVE_NOT_FOUND", "Placement drive not found."));

        if (request.cohortId() != null && !cohortRepository.existsById(request.cohortId())) {
            throw new ResourceNotFoundException("COHORT_NOT_FOUND", "Referenced cohort not found.");
        }

        drive.setCompanyName(request.companyName().trim());
        drive.setRoleTitle(request.roleTitle().trim());
        drive.setDescription(request.description() != null ? request.description().trim() : null);
        drive.setDriveDate(request.driveDate());
        drive.setEligibleDepartments(normalizeDepartments(request.eligibleDepartments()));
        drive.setTargetPassingYear(request.targetPassingYear());
        drive.setMinReadinessScore(request.minReadinessScore());
        drive.setMinAptitudePercentage(request.minAptitudePercentage());
        drive.setMinCodingSolved(request.minCodingSolved());
        drive.setMaxProctoringStrikes(request.maxProctoringStrikes());
        drive.setExcludeEliminated(request.excludeEliminated());
        drive.setCohortId(request.cohortId());
        drive.setStatus(request.status());

        PlacementDrive saved = driveRepository.save(drive);
        auditLogService.record(
            principal,
            AuditAction.DRIVE_UPDATED,
            AuditResourceType.PLACEMENT_DRIVE,
            saved.getId().toString(),
            Map.of("company", saved.getCompanyName(), "status", saved.getStatus().name())
        );
        return toDetailResponse(saved);
    }

    @Transactional
    public DriveShortlistGenerationResponse generateShortlist(UUID driveId, AnalyticsUserPrincipal principal) {
        if (!principal.canManagePlacementDrives()) {
            throw new ForbiddenOperationException(
                "ACCESS_DENIED",
                "Only Placement Officers, Director of Placement, and Admins can generate drive shortlists."
            );
        }
        PlacementDrive drive = driveRepository.findById(driveId)
            .orElseThrow(() -> new ResourceNotFoundException("DRIVE_NOT_FOUND", "Placement drive not found."));

        if (drive.getStatus() != DriveStatus.OPEN && drive.getStatus() != DriveStatus.SHORTLISTING) {
            throw new ConflictException(
                "DRIVE_NOT_OPEN_FOR_SHORTLIST",
                "Drive status must be OPEN or SHORTLISTING to generate candidate shortlists."
            );
        }

        List<StudentReadinessSnapshot> candidates;
        if (drive.getCohortId() != null) {
            Cohort cohort = cohortRepository.findById(drive.getCohortId())
                .orElseThrow(() -> new ResourceNotFoundException("COHORT_NOT_FOUND", "Drive cohort not found."));
            candidates = cohortService.resolveCohortSnapshots(cohort);
        } else {
            candidates = snapshotRepository.findAll();
        }

        Map<UUID, DriveShortlist> existingByStudent = new HashMap<>();
        for (DriveShortlist entry : shortlistRepository.findByDriveId(driveId)) {
            existingByStudent.put(entry.getStudentId(), entry);
        }

        int newlyAdded = 0;
        int preserved = 0;
        int ineligibleCount = 0;
        List<DriveShortlist> toSave = new ArrayList<>();

        for (StudentReadinessSnapshot s : candidates) {
            boolean eligible = isEligibleForDrive(s, drive);
            DriveShortlist existing = existingByStudent.get(s.getStudentId());
            if (existing != null) {
                existing.setEligibilityMatched(eligible);
                existing.setReadinessScoreAtEval(s.getOverallReadinessScore());
                existing.setAptitudeAvgAtEval(s.getAptitudeAvgPercentage());
                existing.setCodingSolvedAtEval(s.getCodingProblemsSolved());
                toSave.add(existing);
                preserved++;
                continue;
            }
            if (!eligible) {
                ineligibleCount++;
                continue;
            }
            DriveShortlist created = new DriveShortlist();
            created.setDriveId(driveId);
            created.setStudentId(s.getStudentId());
            created.setEligibilityMatched(true);
            created.setStage(ShortlistStage.ELIGIBLE);
            created.setReadinessScoreAtEval(s.getOverallReadinessScore());
            created.setAptitudeAvgAtEval(s.getAptitudeAvgPercentage());
            created.setCodingSolvedAtEval(s.getCodingProblemsSolved());
            created.setUpdatedBy(principal.getId());
            toSave.add(created);
            newlyAdded++;
        }

        if (!toSave.isEmpty()) {
            shortlistRepository.saveAll(toSave);
        }

        int totalShortlisted = (int) shortlistRepository.countByDriveId(driveId);
        auditLogService.record(
            principal,
            AuditAction.DRIVE_SHORTLIST_GENERATED,
            AuditResourceType.PLACEMENT_DRIVE,
            driveId.toString(),
            Map.of("newlyAddedCount", newlyAdded, "existingPreservedCount", preserved, "totalShortlistCount", totalShortlisted)
        );

        return new DriveShortlistGenerationResponse(
            driveId,
            newlyAdded,
            preserved,
            ineligibleCount,
            totalShortlisted,
            Instant.now()
        );
    }

    @Transactional(readOnly = true)
    public PagedResponse<DriveShortlistEntryResponse> listShortlist(
        UUID driveId,
        AnalyticsUserPrincipal principal,
        ShortlistStage stage,
        String requestedDepartment,
        int page,
        int size
    ) {
        PlacementDrive drive = loadAccessibleDrive(driveId, principal);
        String scopedDept = studentAnalyticsService.resolveScopedDepartment(principal, requestedDepartment);

        List<DriveShortlist> entries = shortlistRepository.findByDriveId(drive.getId());
        Map<UUID, StudentReadinessSnapshot> snapshots = new HashMap<>();
        if (!entries.isEmpty()) {
            snapshotRepository.findAllById(entries.stream().map(DriveShortlist::getStudentId).toList())
                .forEach(s -> snapshots.put(s.getStudentId(), s));
        }

        List<DriveShortlistEntryResponse> filtered = entries.stream()
            .filter(e -> stage == null || e.getStage() == stage)
            .map(e -> toEntryResponse(e, snapshots.get(e.getStudentId())))
            .filter(java.util.Objects::nonNull)
            .filter(r -> scopedDept == null || r.department().equalsIgnoreCase(scopedDept))
            .sorted((a, b) -> b.readinessScoreAtEval().compareTo(a.readinessScoreAtEval()))
            .toList();

        int boundedPage = Math.max(0, page);
        int boundedSize = Math.min(100, Math.max(1, size));
        int fromIndex = Math.min(boundedPage * boundedSize, filtered.size());
        int toIndex = Math.min(fromIndex + boundedSize, filtered.size());
        return PagedResponse.from(new PageImpl<>(
            filtered.subList(fromIndex, toIndex),
            PageRequest.of(boundedPage, boundedSize),
            filtered.size()
        ));
    }

    @Transactional
    public DriveShortlistEntryResponse updateShortlistStage(
        UUID driveId,
        UUID studentId,
        UpdateShortlistStageRequest request,
        AnalyticsUserPrincipal principal
    ) {
        PlacementDrive drive = loadAccessibleDrive(driveId, principal);
        DriveShortlist entry = shortlistRepository.findByDriveIdAndStudentId(drive.getId(), studentId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "SHORTLIST_ENTRY_NOT_FOUND",
                "Student shortlist entry not found for drive."
            ));
        StudentReadinessSnapshot snapshot = snapshotRepository.findById(studentId)
            .orElseThrow(() -> new ResourceNotFoundException("STUDENT_NOT_FOUND", "Student snapshot not found."));

        if (!principal.canManageDepartment(snapshot.getDepartment())) {
            throw new ForbiddenOperationException(
                "DEPARTMENT_SCOPE_VIOLATION",
                "Department staff can only update shortlist reviews for students in their own department."
            );
        }
        if (principal.isDepartmentScopedStaff()) {
            if (request.stage() != ShortlistStage.ELIGIBLE && request.stage() != ShortlistStage.SHORTLISTED) {
                throw new BusinessRuleException(
                    "INVALID_SHORTLIST_TRANSITION",
                    "Department staff may only set ELIGIBLE or SHORTLISTED; Placement Officers/Admins manage interview & offer stages."
                );
            }
        } else if (!principal.canManagePlacementDrives()) {
            throw new ForbiddenOperationException(
                "ACCESS_DENIED",
                "Technical Trainers have read-only access to placement drive shortlists."
            );
        }

        entry.setStage(request.stage());
        if (request.reviewerNotes() != null) {
            entry.setReviewerNotes(request.reviewerNotes().trim());
        }
        entry.setUpdatedBy(principal.getId());
        DriveShortlist saved = shortlistRepository.save(entry);

        auditLogService.record(
            principal,
            AuditAction.DRIVE_SHORTLIST_STAGE_UPDATED,
            AuditResourceType.PLACEMENT_DRIVE,
            driveId.toString(),
            Map.of("studentId", studentId.toString(), "stage", saved.getStage().name())
        );

        return toEntryResponse(saved, snapshot);
    }

    @Transactional(readOnly = true)
    public PagedResponse<StudentDriveStatusResponse> getMyDrives(
        AnalyticsUserPrincipal principal,
        int page,
        int size
    ) {
        if (principal.getRole() != Role.STUDENT) {
            throw new ForbiddenOperationException("ACCESS_DENIED", "Endpoint is restricted to students.");
        }

        StudentReadinessSnapshot snapshot = snapshotRepository.findById(principal.getId()).orElse(null);
        String dept = snapshot != null ? snapshot.getDepartment() : principal.getDepartment();
        Integer passingYear = snapshot != null ? snapshot.getPassingYear() : principal.getPassingYear();

        Map<UUID, DriveShortlist> myShortlists = new HashMap<>();
        for (DriveShortlist sl : shortlistRepository.findByStudentId(principal.getId())) {
            myShortlists.put(sl.getDriveId(), sl);
        }

        List<PlacementDrive> allDrives = driveRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
        List<StudentDriveStatusResponse> visible = new ArrayList<>();

        for (PlacementDrive d : allDrives) {
            DriveShortlist sl = myShortlists.get(d.getId());
            boolean activeDrive = d.getStatus() == DriveStatus.OPEN || d.getStatus() == DriveStatus.SHORTLISTING;
            boolean deptMatch = departmentMatchesDrive(d.getEligibleDepartments(), dept);
            boolean yearMatch = passingYear != null && passingYear == d.getTargetPassingYear();
            if (sl != null || (activeDrive && deptMatch && yearMatch)) {
                boolean eligible = snapshot != null && isEligibleForDrive(snapshot, d);
                visible.add(new StudentDriveStatusResponse(
                    d.getId(),
                    d.getCompanyName(),
                    d.getRoleTitle(),
                    d.getDescription(),
                    d.getDriveDate(),
                    d.getEligibleDepartments(),
                    d.getTargetPassingYear(),
                    d.getMinReadinessScore(),
                    d.getMinAptitudePercentage(),
                    d.getMinCodingSolved(),
                    d.getMaxProctoringStrikes(),
                    d.isExcludeEliminated(),
                    d.getStatus(),
                    eligible,
                    sl != null ? sl.getStage() : null,
                    sl != null ? sl.getReviewerNotes() : null
                ));
            }
        }

        int boundedPage = Math.max(0, page);
        int boundedSize = Math.min(50, Math.max(1, size));
        int fromIndex = Math.min(boundedPage * boundedSize, visible.size());
        int toIndex = Math.min(fromIndex + boundedSize, visible.size());
        return PagedResponse.from(new PageImpl<>(
            visible.subList(fromIndex, toIndex),
            PageRequest.of(boundedPage, boundedSize),
            visible.size()
        ));
    }

    public static boolean isEligibleForDrive(StudentReadinessSnapshot s, PlacementDrive drive) {
        if (!s.isActive()) {
            return false;
        }
        if (s.getPassingYear() == null || s.getPassingYear() != drive.getTargetPassingYear()) {
            return false;
        }
        if (!departmentMatchesDrive(drive.getEligibleDepartments(), s.getDepartment())) {
            return false;
        }
        if (s.getOverallReadinessScore().compareTo(drive.getMinReadinessScore()) < 0) {
            return false;
        }
        if (s.getAptitudeAvgPercentage().compareTo(drive.getMinAptitudePercentage()) < 0) {
            return false;
        }
        if (s.getCodingProblemsSolved() < drive.getMinCodingSolved()) {
            return false;
        }
        if (s.getAptitudeTotalStrikes() > drive.getMaxProctoringStrikes()) {
            return false;
        }
        if (drive.isExcludeEliminated() && s.getAptitudeEliminatedCount() > 0) {
            return false;
        }
        return true;
    }

    private PlacementDrive loadAccessibleDrive(UUID driveId, AnalyticsUserPrincipal principal) {
        PlacementDrive drive = driveRepository.findById(driveId)
            .orElseThrow(() -> new ResourceNotFoundException("DRIVE_NOT_FOUND", "Placement drive not found."));
        if (principal.canAccessAllDepartments()) {
            return drive;
        }
        if (!departmentMatchesDrive(drive.getEligibleDepartments(), principal.getDepartment())) {
            throw new ForbiddenOperationException(
                "DEPARTMENT_SCOPE_VIOLATION",
                "Department staff cannot access placement drives that do not target their department."
            );
        }
        return drive;
    }

    private PlacementDriveDetailResponse toDetailResponse(PlacementDrive d) {
        List<DriveShortlist> entries = shortlistRepository.findByDriveId(d.getId());
        Map<ShortlistStage, Long> stageCounts = new EnumMap<>(ShortlistStage.class);
        for (ShortlistStage stage : ShortlistStage.values()) {
            stageCounts.put(stage, 0L);
        }
        for (DriveShortlist e : entries) {
            stageCounts.merge(e.getStage(), 1L, Long::sum);
        }
        return new PlacementDriveDetailResponse(
            d.getId(),
            d.getCompanyName(),
            d.getRoleTitle(),
            d.getDescription(),
            d.getDriveDate(),
            d.getEligibleDepartments(),
            d.getTargetPassingYear(),
            d.getMinReadinessScore(),
            d.getMinAptitudePercentage(),
            d.getMinCodingSolved(),
            d.getMaxProctoringStrikes(),
            d.isExcludeEliminated(),
            d.getCohortId(),
            d.getStatus(),
            entries.size(),
            stageCounts,
            d.getCreatedBy(),
            d.getCreatedAt(),
            d.getUpdatedAt()
        );
    }

    private static DriveShortlistEntryResponse toEntryResponse(DriveShortlist e, StudentReadinessSnapshot s) {
        if (s == null) {
            return null;
        }
        return new DriveShortlistEntryResponse(
            e.getId(),
            e.getDriveId(),
            e.getStudentId(),
            s.getStudentName(),
            s.getStudentEmail(),
            s.getDepartment(),
            s.getPassingYear(),
            s.getDesignation(),
            e.isEligibilityMatched(),
            e.getStage(),
            e.getReadinessScoreAtEval(),
            e.getAptitudeAvgAtEval(),
            e.getCodingSolvedAtEval(),
            s.getOverallReadinessScore(),
            s.getReadinessBand(),
            e.getReviewerNotes(),
            e.getUpdatedBy(),
            e.getUpdatedAt()
        );
    }

    private static boolean departmentMatchesDrive(List<String> eligibleDepartments, String department) {
        if (eligibleDepartments == null || eligibleDepartments.isEmpty() || department == null) {
            return false;
        }
        String norm = department.trim().toLowerCase(Locale.ROOT);
        for (String item : eligibleDepartments) {
            if (item == null) continue;
            String candidate = item.trim().toLowerCase(Locale.ROOT);
            if (candidate.equals("all") || candidate.equals(norm)) {
                return true;
            }
        }
        return false;
    }

    private static List<String> normalizeDepartments(List<String> departments) {
        Set<String> seen = new HashSet<>();
        List<String> normalized = new ArrayList<>();
        for (String d : departments) {
            if (d == null || d.isBlank()) continue;
            String val = d.trim().equalsIgnoreCase("ALL") ? "ALL" : d.trim();
            if (seen.add(val.toLowerCase(Locale.ROOT))) {
                normalized.add(val);
            }
        }
        return normalized;
    }
}
