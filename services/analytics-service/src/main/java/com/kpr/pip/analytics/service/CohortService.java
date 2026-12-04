package com.kpr.pip.analytics.service;

import com.kpr.pip.analytics.dto.request.CreateCohortRequest;
import com.kpr.pip.analytics.dto.request.UpdateCohortMembersRequest;
import com.kpr.pip.analytics.dto.request.UpdateCohortRequest;
import com.kpr.pip.analytics.dto.response.CohortDetailResponse;
import com.kpr.pip.analytics.dto.response.CohortSummaryResponse;
import com.kpr.pip.analytics.dto.response.PagedResponse;
import com.kpr.pip.analytics.dto.response.StudentReadinessSummaryResponse;
import com.kpr.pip.analytics.entity.AuditAction;
import com.kpr.pip.analytics.entity.AuditResourceType;
import com.kpr.pip.analytics.entity.Cohort;
import com.kpr.pip.analytics.entity.CohortMember;
import com.kpr.pip.analytics.entity.CohortType;
import com.kpr.pip.analytics.entity.ReadinessBand;
import com.kpr.pip.analytics.entity.StudentReadinessSnapshot;
import com.kpr.pip.analytics.entity.SyncedStudent;
import com.kpr.pip.analytics.exception.BusinessRuleException;
import com.kpr.pip.analytics.exception.ConflictException;
import com.kpr.pip.analytics.exception.ForbiddenOperationException;
import com.kpr.pip.analytics.exception.ResourceNotFoundException;
import com.kpr.pip.analytics.repository.CohortMemberRepository;
import com.kpr.pip.analytics.repository.CohortRepository;
import com.kpr.pip.analytics.repository.StudentReadinessSnapshotRepository;
import com.kpr.pip.analytics.repository.SyncedStudentRepository;
import com.kpr.pip.analytics.security.AnalyticsUserPrincipal;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
public class CohortService {

    private final CohortRepository cohortRepository;
    private final CohortMemberRepository memberRepository;
    private final SyncedStudentRepository studentRepository;
    private final StudentReadinessSnapshotRepository snapshotRepository;
    private final StudentAnalyticsService studentAnalyticsService;
    private final AuditLogService auditLogService;

    public CohortService(
        CohortRepository cohortRepository,
        CohortMemberRepository memberRepository,
        SyncedStudentRepository studentRepository,
        StudentReadinessSnapshotRepository snapshotRepository,
        StudentAnalyticsService studentAnalyticsService,
        AuditLogService auditLogService
    ) {
        this.cohortRepository = cohortRepository;
        this.memberRepository = memberRepository;
        this.studentRepository = studentRepository;
        this.snapshotRepository = snapshotRepository;
        this.studentAnalyticsService = studentAnalyticsService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public CohortDetailResponse createCohort(CreateCohortRequest request, AnalyticsUserPrincipal principal) {
        String normalizedDept = normalizeDepartment(request.department());
        enforceDepartmentAccess(principal, normalizedDept);

        String trimmedName = request.name().trim();
        if (cohortRepository.existsByNameIgnoreCase(trimmedName)) {
            throw new ConflictException("COHORT_NAME_EXISTS", "A cohort with that name already exists.");
        }

        Cohort cohort = new Cohort();
        cohort.setName(trimmedName);
        cohort.setDescription(request.description() != null ? request.description().trim() : null);
        cohort.setCohortType(request.cohortType());
        cohort.setDepartment(normalizedDept);
        cohort.setTargetPassingYear(request.targetPassingYear());
        cohort.setFilterCriteria(request.filterCriteria() != null ? new HashMap<>(request.filterCriteria()) : Map.of());
        cohort.setArchived(false);
        cohort.setCreatedBy(principal.getId());

        Cohort saved = cohortRepository.save(cohort);
        auditLogService.record(
            principal,
            AuditAction.COHORT_CREATED,
            AuditResourceType.COHORT,
            saved.getId().toString(),
            Map.of("name", saved.getName(), "type", saved.getCohortType().name(), "department", saved.getDepartment())
        );
        return buildDetailResponse(saved);
    }

    @Transactional(readOnly = true)
    public PagedResponse<CohortSummaryResponse> listCohorts(
        AnalyticsUserPrincipal principal,
        String requestedDepartment,
        Integer passingYear,
        CohortType cohortType,
        Boolean archived,
        int page,
        int size
    ) {
        String scopedDept = studentAnalyticsService.resolveScopedDepartment(principal, requestedDepartment);
        Pageable pageable = PageRequest.of(
            Math.max(0, page),
            Math.min(100, Math.max(1, size)),
            Sort.by(Sort.Direction.DESC, "updatedAt")
        );

        Specification<Cohort> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (scopedDept != null) {
                predicates.add(cb.or(
                    cb.equal(cb.lower(root.get("department")), scopedDept.toLowerCase(Locale.ROOT)),
                    cb.equal(cb.upper(root.get("department")), "ALL")
                ));
            }
            if (passingYear != null) {
                predicates.add(cb.equal(root.get("targetPassingYear"), passingYear));
            }
            if (cohortType != null) {
                predicates.add(cb.equal(root.get("cohortType"), cohortType));
            }
            if (archived != null) {
                predicates.add(cb.equal(root.get("archived"), archived));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<Cohort> results = cohortRepository.findAll(spec, pageable);
        return PagedResponse.from(results.map(cohort -> {
            List<StudentReadinessSnapshot> members = resolveCohortSnapshots(cohort);
            return new CohortSummaryResponse(
                cohort.getId(),
                cohort.getName(),
                cohort.getDescription(),
                cohort.getCohortType(),
                cohort.getDepartment(),
                cohort.getTargetPassingYear(),
                cohort.isArchived(),
                members.size(),
                averageReadiness(members),
                cohort.getCreatedBy(),
                cohort.getCreatedAt(),
                cohort.getUpdatedAt()
            );
        }));
    }

    @Transactional(readOnly = true)
    public CohortDetailResponse getCohort(UUID cohortId, AnalyticsUserPrincipal principal) {
        Cohort cohort = loadAccessibleCohort(cohortId, principal, false);
        return buildDetailResponse(cohort);
    }

    @Transactional
    public CohortDetailResponse updateCohort(
        UUID cohortId,
        UpdateCohortRequest request,
        AnalyticsUserPrincipal principal
    ) {
        Cohort cohort = loadAccessibleCohort(cohortId, principal, true);
        String normalizedDept = normalizeDepartment(request.department());
        enforceDepartmentAccess(principal, normalizedDept);

        String trimmedName = request.name().trim();
        if (cohortRepository.existsByNameIgnoreCaseAndIdNot(trimmedName, cohortId)) {
            throw new ConflictException("COHORT_NAME_EXISTS", "A cohort with that name already exists.");
        }

        cohort.setName(trimmedName);
        cohort.setDescription(request.description() != null ? request.description().trim() : null);
        cohort.setDepartment(normalizedDept);
        cohort.setTargetPassingYear(request.targetPassingYear());
        if (request.filterCriteria() != null) {
            cohort.setFilterCriteria(new HashMap<>(request.filterCriteria()));
        }
        if (request.archived() != null) {
            cohort.setArchived(request.archived());
        }

        Cohort saved = cohortRepository.save(cohort);
        auditLogService.record(
            principal,
            AuditAction.COHORT_UPDATED,
            AuditResourceType.COHORT,
            saved.getId().toString(),
            Map.of("name", saved.getName(), "archived", saved.isArchived())
        );
        return buildDetailResponse(saved);
    }

    @Transactional
    public CohortDetailResponse updateMembers(
        UUID cohortId,
        UpdateCohortMembersRequest request,
        AnalyticsUserPrincipal principal
    ) {
        Cohort cohort = loadAccessibleCohort(cohortId, principal, true);
        if (cohort.getCohortType() != CohortType.CURATED) {
            throw new BusinessRuleException(
                "COHORT_NOT_CURATED",
                "Explicit members can only be modified on CURATED cohorts."
            );
        }

        int added = 0;
        int removed = 0;
        if (request.addStudentIds() != null && !request.addStudentIds().isEmpty()) {
            List<SyncedStudent> found = studentRepository.findAllById(request.addStudentIds());
            Map<UUID, SyncedStudent> byId = new HashMap<>();
            for (SyncedStudent s : found) {
                byId.put(s.getStudentId(), s);
            }
            for (UUID studentId : request.addStudentIds()) {
                SyncedStudent student = byId.get(studentId);
                if (student == null) {
                    throw new ResourceNotFoundException("STUDENT_NOT_FOUND", "Student not found: " + studentId);
                }
                if (!principal.canManageDepartment(student.getDepartment())) {
                    throw new ForbiddenOperationException(
                        "DEPARTMENT_SCOPE_VIOLATION",
                        "Cannot add student from another department into cohort."
                    );
                }
                if (!memberRepository.existsByCohortIdAndStudentId(cohortId, studentId)) {
                    CohortMember member = new CohortMember();
                    member.setCohortId(cohortId);
                    member.setStudentId(studentId);
                    member.setAddedBy(principal.getId());
                    member.setNotes(request.notes() != null ? request.notes().trim() : null);
                    memberRepository.save(member);
                    added++;
                }
            }
        }

        if (request.removeStudentIds() != null && !request.removeStudentIds().isEmpty()) {
            memberRepository.deleteByCohortIdAndStudentIdIn(cohortId, request.removeStudentIds());
            removed = request.removeStudentIds().size();
        }

        auditLogService.record(
            principal,
            AuditAction.COHORT_MEMBERS_UPDATED,
            AuditResourceType.COHORT,
            cohort.getId().toString(),
            Map.of("addedCount", added, "removedRequestedCount", removed)
        );
        return buildDetailResponse(cohort);
    }

    @Transactional(readOnly = true)
    public PagedResponse<StudentReadinessSummaryResponse> listMembers(
        UUID cohortId,
        AnalyticsUserPrincipal principal,
        int page,
        int size
    ) {
        Cohort cohort = loadAccessibleCohort(cohortId, principal, false);
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.min(100, Math.max(1, size));

        List<StudentReadinessSnapshot> allMembers = resolveCohortSnapshots(cohort);
        if (principal.isDepartmentScopedStaff()) {
            String dept = principal.getDepartment();
            allMembers = allMembers.stream()
                .filter(s -> s.getDepartment().equalsIgnoreCase(dept))
                .toList();
        }

        int fromIndex = Math.min(boundedPage * boundedSize, allMembers.size());
        int toIndex = Math.min(fromIndex + boundedSize, allMembers.size());
        List<StudentReadinessSummaryResponse> slice = allMembers.subList(fromIndex, toIndex).stream()
            .map(StudentAnalyticsService::toSummaryResponse)
            .toList();

        Page<StudentReadinessSummaryResponse> pageObj = new PageImpl<>(
            slice,
            PageRequest.of(boundedPage, boundedSize),
            allMembers.size()
        );
        return PagedResponse.from(pageObj);
    }

    @Transactional(readOnly = true)
    public List<StudentReadinessSnapshot> resolveCohortSnapshots(Cohort cohort) {
        if (cohort.getCohortType() == CohortType.CURATED) {
            List<UUID> studentIds = memberRepository.findByCohortId(cohort.getId()).stream()
                .map(CohortMember::getStudentId)
                .toList();
            if (studentIds.isEmpty()) {
                return List.of();
            }
            return snapshotRepository.findAllById(studentIds).stream()
                .sorted((a, b) -> b.getOverallReadinessScore().compareTo(a.getOverallReadinessScore()))
                .toList();
        }

        Map<String, Object> criteria = cohort.getFilterCriteria() != null ? cohort.getFilterCriteria() : Map.of();
        BigDecimal minScore = parseBigDecimal(criteria.get("minReadinessScore"));
        ReadinessBand band = parseReadinessBand(criteria.get("readinessBand"));
        String dept = cohort.getDepartment().equalsIgnoreCase("ALL") ? null : cohort.getDepartment();

        Specification<StudentReadinessSnapshot> spec = studentAnalyticsService.buildStudentSpecification(
            dept,
            cohort.getTargetPassingYear(),
            band,
            minScore,
            null,
            null
        );
        return snapshotRepository.findAll(
            spec,
            Sort.by(Sort.Direction.DESC, "overallReadinessScore")
        );
    }

    private Cohort loadAccessibleCohort(UUID cohortId, AnalyticsUserPrincipal principal, boolean writeOperation) {
        Cohort cohort = cohortRepository.findById(cohortId)
            .orElseThrow(() -> new ResourceNotFoundException("COHORT_NOT_FOUND", "Cohort not found."));
        if (principal.canAccessAllDepartments()) {
            return cohort;
        }
        if (cohort.getDepartment().equalsIgnoreCase("ALL")) {
            if (writeOperation) {
                throw new ForbiddenOperationException(
                    "DEPARTMENT_SCOPE_VIOLATION",
                    "Department staff cannot modify institution-wide cohorts."
                );
            }
            return cohort;
        }
        if (!principal.canManageDepartment(cohort.getDepartment())) {
            throw new ForbiddenOperationException(
                "DEPARTMENT_SCOPE_VIOLATION",
                "Department staff cannot access cohorts owned by another department."
            );
        }
        return cohort;
    }

    private static void enforceDepartmentAccess(AnalyticsUserPrincipal principal, String normalizedDept) {
        if (!principal.canManageDepartment(normalizedDept)) {
            throw new ForbiddenOperationException(
                "DEPARTMENT_SCOPE_VIOLATION",
                "Department staff can only create or manage cohorts for their own department (" + principal.getDepartment() + ")."
            );
        }
    }

    private CohortDetailResponse buildDetailResponse(Cohort cohort) {
        List<StudentReadinessSnapshot> members = resolveCohortSnapshots(cohort);
        long ready = members.stream().filter(s -> s.getReadinessBand() == ReadinessBand.READY).count();
        long developing = members.stream().filter(s -> s.getReadinessBand() == ReadinessBand.DEVELOPING).count();
        long atRisk = members.stream().filter(s -> s.getReadinessBand() == ReadinessBand.AT_RISK).count();

        return new CohortDetailResponse(
            cohort.getId(),
            cohort.getName(),
            cohort.getDescription(),
            cohort.getCohortType(),
            cohort.getDepartment(),
            cohort.getTargetPassingYear(),
            cohort.getFilterCriteria(),
            cohort.isArchived(),
            members.size(),
            averageReadiness(members),
            ready,
            developing,
            atRisk,
            cohort.getCreatedBy(),
            cohort.getCreatedAt(),
            cohort.getUpdatedAt()
        );
    }

    private static BigDecimal averageReadiness(Collection<StudentReadinessSnapshot> members) {
        if (members.isEmpty()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal sum = BigDecimal.ZERO;
        for (StudentReadinessSnapshot s : members) {
            sum = sum.add(s.getOverallReadinessScore());
        }
        return sum.divide(BigDecimal.valueOf(members.size()), 2, RoundingMode.HALF_UP);
    }

    private static String normalizeDepartment(String dept) {
        String trimmed = dept.trim();
        return trimmed.equalsIgnoreCase("ALL") ? "ALL" : trimmed;
    }

    private static BigDecimal parseBigDecimal(Object value) {
        if (value == null) return null;
        try {
            return new BigDecimal(value.toString().trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static ReadinessBand parseReadinessBand(Object value) {
        if (value == null) return null;
        try {
            return ReadinessBand.valueOf(value.toString().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
