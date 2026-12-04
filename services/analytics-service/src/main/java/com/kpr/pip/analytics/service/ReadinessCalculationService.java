package com.kpr.pip.analytics.service;

import com.kpr.pip.analytics.dto.request.UpsertReadinessConfigRequest;
import com.kpr.pip.analytics.dto.response.ReadinessConfigResponse;
import com.kpr.pip.analytics.entity.AttemptStatus;
import com.kpr.pip.analytics.entity.AuditAction;
import com.kpr.pip.analytics.entity.AuditResourceType;
import com.kpr.pip.analytics.entity.ProblemDifficulty;
import com.kpr.pip.analytics.entity.ReadinessBand;
import com.kpr.pip.analytics.entity.ReadinessConfig;
import com.kpr.pip.analytics.entity.StudentReadinessSnapshot;
import com.kpr.pip.analytics.entity.SubmissionVerdict;
import com.kpr.pip.analytics.entity.SyncedAptitudeAttempt;
import com.kpr.pip.analytics.entity.SyncedCodingSubmission;
import com.kpr.pip.analytics.entity.SyncedStudent;
import com.kpr.pip.analytics.exception.BusinessRuleException;
import com.kpr.pip.analytics.exception.ForbiddenOperationException;
import com.kpr.pip.analytics.exception.ResourceNotFoundException;
import com.kpr.pip.analytics.repository.ReadinessConfigRepository;
import com.kpr.pip.analytics.repository.StudentReadinessSnapshotRepository;
import com.kpr.pip.analytics.repository.SyncedAptitudeAttemptRepository;
import com.kpr.pip.analytics.repository.SyncedCodingSubmissionRepository;
import com.kpr.pip.analytics.repository.SyncedStudentRepository;
import com.kpr.pip.analytics.security.AnalyticsUserPrincipal;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages configurable readiness scoring profiles and recomputes materialized student readiness snapshots.
 */
@Service
public class ReadinessCalculationService {

    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    private final ReadinessConfigRepository configRepository;
    private final SyncedStudentRepository studentRepository;
    private final SyncedAptitudeAttemptRepository attemptRepository;
    private final SyncedCodingSubmissionRepository submissionRepository;
    private final StudentReadinessSnapshotRepository snapshotRepository;
    private final AuditLogService auditLogService;

    public ReadinessCalculationService(
        ReadinessConfigRepository configRepository,
        SyncedStudentRepository studentRepository,
        SyncedAptitudeAttemptRepository attemptRepository,
        SyncedCodingSubmissionRepository submissionRepository,
        StudentReadinessSnapshotRepository snapshotRepository,
        AuditLogService auditLogService
    ) {
        this.configRepository = configRepository;
        this.studentRepository = studentRepository;
        this.attemptRepository = attemptRepository;
        this.submissionRepository = submissionRepository;
        this.snapshotRepository = snapshotRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<ReadinessConfigResponse> listConfigs() {
        return configRepository.findByActiveTrueOrderByUpdatedAtDesc().stream()
            .map(ReadinessCalculationService::toResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public ReadinessConfigResponse resolveActiveConfigDto(String department, Integer passingYear) {
        return toResponse(resolveConfigEntity(
            configRepository.findByActiveTrueOrderByUpdatedAtDesc(),
            department,
            passingYear
        ));
    }

    @Transactional
    public ReadinessConfigResponse upsertConfig(
        UpsertReadinessConfigRequest request,
        AnalyticsUserPrincipal principal
    ) {
        if (!principal.canManageConfigsAndAudit()) {
            throw new ForbiddenOperationException(
                "ACCESS_DENIED",
                "Only Director of Placement and Platform Admin can update readiness scoring configuration."
            );
        }

        BigDecimal weightSum = request.aptitudeWeight()
            .add(request.codingWeight())
            .add(request.consistencyWeight());
        if (weightSum.compareTo(HUNDRED) != 0) {
            throw new BusinessRuleException(
                "INVALID_WEIGHT_SUM",
                "aptitudeWeight + codingWeight + consistencyWeight must equal 100.00."
            );
        }
        if (request.developingThresholdScore().compareTo(request.readyThresholdScore()) >= 0) {
            throw new BusinessRuleException(
                "INVALID_WEIGHT_SUM",
                "developingThresholdScore must be strictly less than readyThresholdScore."
            );
        }

        String normalizedDept = request.department().trim().equalsIgnoreCase("ALL")
            ? "ALL"
            : request.department().trim();

        ReadinessConfig config = (request.targetPassingYear() != null
            ? configRepository.findFirstByDepartmentAndTargetPassingYearAndActiveTrue(
                normalizedDept,
                request.targetPassingYear()
            )
            : configRepository.findFirstByDepartmentAndTargetPassingYearIsNullAndActiveTrue(normalizedDept))
            .orElseGet(ReadinessConfig::new);

        config.setName(request.name().trim());
        config.setDepartment(normalizedDept);
        config.setTargetPassingYear(request.targetPassingYear());
        config.setAptitudeWeight(request.aptitudeWeight().setScale(2, RoundingMode.HALF_UP));
        config.setCodingWeight(request.codingWeight().setScale(2, RoundingMode.HALF_UP));
        config.setConsistencyWeight(request.consistencyWeight().setScale(2, RoundingMode.HALF_UP));
        config.setMinAptitudeTests(request.minAptitudeTests());
        config.setMinCodingSolved(request.minCodingSolved());
        config.setReadyThresholdScore(request.readyThresholdScore().setScale(2, RoundingMode.HALF_UP));
        config.setDevelopingThresholdScore(request.developingThresholdScore().setScale(2, RoundingMode.HALF_UP));
        config.setActive(true);
        config.setCreatedBy(principal.getId());

        ReadinessConfig saved = configRepository.save(config);
        recalculateAllSnapshots();

        auditLogService.record(
            principal,
            AuditAction.READINESS_CONFIG_UPDATED,
            AuditResourceType.READINESS_CONFIG,
            saved.getId().toString(),
            Map.of(
                "department", saved.getDepartment(),
                "targetPassingYear", saved.getTargetPassingYear() != null ? saved.getTargetPassingYear() : "ALL",
                "aptitudeWeight", saved.getAptitudeWeight(),
                "codingWeight", saved.getCodingWeight(),
                "consistencyWeight", saved.getConsistencyWeight()
            )
        );

        return toResponse(saved);
    }

    @Transactional
    public int recalculateAllSnapshots() {
        List<ReadinessConfig> activeConfigs = configRepository.findByActiveTrueOrderByUpdatedAtDesc();
        if (activeConfigs.isEmpty()) {
            throw new ResourceNotFoundException(
                "READINESS_CONFIG_NOT_FOUND",
                "No active readiness configuration found."
            );
        }

        List<SyncedStudent> students = studentRepository.findAll();
        if (students.isEmpty()) {
            return 0;
        }

        Map<UUID, List<SyncedAptitudeAttempt>> attemptsByStudent = new HashMap<>();
        for (SyncedAptitudeAttempt attempt : attemptRepository.findAll()) {
            attemptsByStudent.computeIfAbsent(attempt.getStudentId(), ignored -> new java.util.ArrayList<>())
                .add(attempt);
        }

        Map<UUID, List<SyncedCodingSubmission>> submissionsByStudent = new HashMap<>();
        for (SyncedCodingSubmission submission : submissionRepository.findAll()) {
            submissionsByStudent.computeIfAbsent(submission.getStudentId(), ignored -> new java.util.ArrayList<>())
                .add(submission);
        }

        Map<UUID, StudentReadinessSnapshot> existingSnapshots = new HashMap<>();
        for (StudentReadinessSnapshot snapshot : snapshotRepository.findAll()) {
            existingSnapshots.put(snapshot.getStudentId(), snapshot);
        }

        Instant now = Instant.now();
        List<StudentReadinessSnapshot> toSave = new java.util.ArrayList<>(students.size());

        for (SyncedStudent student : students) {
            ReadinessConfig config = resolveConfigEntity(
                activeConfigs,
                student.getDepartment(),
                student.getPassingYear()
            );
            StudentReadinessSnapshot snapshot = existingSnapshots.getOrDefault(
                student.getStudentId(),
                new StudentReadinessSnapshot()
            );
            populateSnapshot(
                snapshot,
                student,
                config,
                attemptsByStudent.getOrDefault(student.getStudentId(), List.of()),
                submissionsByStudent.getOrDefault(student.getStudentId(), List.of()),
                now
            );
            toSave.add(snapshot);
        }

        snapshotRepository.saveAll(toSave);
        return toSave.size();
    }

    private void populateSnapshot(
        StudentReadinessSnapshot snapshot,
        SyncedStudent student,
        ReadinessConfig config,
        List<SyncedAptitudeAttempt> attempts,
        List<SyncedCodingSubmission> submissions,
        Instant now
    ) {
        snapshot.setStudentId(student.getStudentId());
        snapshot.setStudentName(student.getName());
        snapshot.setStudentEmail(student.getEmail());
        snapshot.setDepartment(student.getDepartment());
        snapshot.setPassingYear(student.getPassingYear());
        snapshot.setDesignation(student.getDesignation());
        snapshot.setActive(student.isActive());
        snapshot.setReadinessConfigId(config.getId());

        int finalizedAttempts = 0;
        int passedCount = 0;
        int totalStrikes = 0;
        int eliminatedCount = 0;
        BigDecimal pctSum = BigDecimal.ZERO;
        BigDecimal bestPct = BigDecimal.ZERO;
        Instant lastActivity = null;

        for (SyncedAptitudeAttempt attempt : attempts) {
            totalStrikes += Math.max(0, attempt.getStrikeCount());
            Instant activityTs = attempt.getSubmittedAt() != null ? attempt.getSubmittedAt() : attempt.getStartedAt();
            lastActivity = maxInstant(lastActivity, activityTs);

            if (attempt.getStatus() != AttemptStatus.IN_PROGRESS) {
                finalizedAttempts++;
                BigDecimal pct = attempt.getPercentage() != null ? attempt.getPercentage() : BigDecimal.ZERO;
                pctSum = pctSum.add(pct);
                if (pct.compareTo(bestPct) > 0) {
                    bestPct = pct;
                }
                if (attempt.getStatus() == AttemptStatus.ELIMINATED) {
                    eliminatedCount++;
                } else if (attempt.isPassed()) {
                    passedCount++;
                }
            }
        }

        BigDecimal avgAptitude = finalizedAttempts > 0
            ? pctSum.divide(BigDecimal.valueOf(finalizedAttempts), 2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        int totalSubmissions = submissions.size();
        int acceptedSubmissions = 0;
        Map<UUID, BigDecimal> bestScoreByProblem = new HashMap<>();
        Map<UUID, ProblemDifficulty> solvedProblems = new HashMap<>();
        Set<UUID> attemptedProblems = new HashSet<>();

        for (SyncedCodingSubmission sub : submissions) {
            lastActivity = maxInstant(lastActivity, sub.getSubmittedAt());
            attemptedProblems.add(sub.getProblemId());
            BigDecimal subScore = sub.getScorePercentage() != null ? sub.getScorePercentage() : BigDecimal.ZERO;
            bestScoreByProblem.merge(sub.getProblemId(), subScore, BigDecimal::max);
            if (sub.getVerdict() == SubmissionVerdict.ACCEPTED) {
                acceptedSubmissions++;
                solvedProblems.putIfAbsent(sub.getProblemId(), sub.getDifficulty());
            }
        }

        int easySolved = 0;
        int mediumSolved = 0;
        int hardSolved = 0;
        for (ProblemDifficulty diff : solvedProblems.values()) {
            switch (diff) {
                case EASY -> easySolved++;
                case MEDIUM -> mediumSolved++;
                case HARD -> hardSolved++;
            }
        }

        BigDecimal meanBestCodingScore = BigDecimal.ZERO;
        if (!bestScoreByProblem.isEmpty()) {
            BigDecimal sumBest = BigDecimal.ZERO;
            for (BigDecimal val : bestScoreByProblem.values()) {
                sumBest = sumBest.add(val);
            }
            meanBestCodingScore = sumBest.divide(
                BigDecimal.valueOf(bestScoreByProblem.size()),
                2,
                RoundingMode.HALF_UP
            );
        }

        int solvedCount = solvedProblems.size();
        double solvedRatio = config.getMinCodingSolved() > 0
            ? Math.min(1.0, (double) solvedCount / config.getMinCodingSolved())
            : (solvedCount > 0 ? 1.0 : 0.0);
        BigDecimal codingProficiency = BigDecimal.valueOf(solvedRatio * 70.0)
            .add(meanBestCodingScore.multiply(new BigDecimal("0.30")))
            .min(HUNDRED)
            .setScale(2, RoundingMode.HALF_UP);

        double aptBenchmarkRatio = config.getMinAptitudeTests() > 0
            ? Math.min(1.0, (double) finalizedAttempts / config.getMinAptitudeTests())
            : (finalizedAttempts > 0 ? 1.0 : 0.0);
        double rawConsistency = (aptBenchmarkRatio * 50.0) + (solvedRatio * 50.0) - Math.min(30.0, eliminatedCount * 15.0);
        BigDecimal consistency = BigDecimal.valueOf(Math.max(0.0, Math.min(100.0, rawConsistency)))
            .setScale(2, RoundingMode.HALF_UP);

        BigDecimal overall = avgAptitude.multiply(config.getAptitudeWeight())
            .add(codingProficiency.multiply(config.getCodingWeight()))
            .add(consistency.multiply(config.getConsistencyWeight()))
            .divide(HUNDRED, 2, RoundingMode.HALF_UP);
        overall = overall.max(BigDecimal.ZERO).min(HUNDRED).setScale(2, RoundingMode.HALF_UP);

        ReadinessBand band;
        if (overall.compareTo(config.getReadyThresholdScore()) >= 0) {
            band = ReadinessBand.READY;
        } else if (overall.compareTo(config.getDevelopingThresholdScore()) >= 0) {
            band = ReadinessBand.DEVELOPING;
        } else {
            band = ReadinessBand.AT_RISK;
        }

        snapshot.setAptitudeAttemptsCount(finalizedAttempts);
        snapshot.setAptitudePassedCount(passedCount);
        snapshot.setAptitudeAvgPercentage(avgAptitude);
        snapshot.setAptitudeBestPercentage(bestPct.setScale(2, RoundingMode.HALF_UP));
        snapshot.setAptitudeTotalStrikes(totalStrikes);
        snapshot.setAptitudeEliminatedCount(eliminatedCount);
        snapshot.setCodingSubmissionsCount(totalSubmissions);
        snapshot.setCodingAcceptedSubmissions(acceptedSubmissions);
        snapshot.setCodingProblemsAttempted(attemptedProblems.size());
        snapshot.setCodingProblemsSolved(solvedCount);
        snapshot.setCodingEasySolved(easySolved);
        snapshot.setCodingMediumSolved(mediumSolved);
        snapshot.setCodingHardSolved(hardSolved);
        snapshot.setCodingAvgScore(codingProficiency);
        snapshot.setConsistencyScore(consistency);
        snapshot.setOverallReadinessScore(overall);
        snapshot.setReadinessBand(band);
        snapshot.setLastActivityAt(lastActivity);
        snapshot.setComputedAt(now);
    }

    private static ReadinessConfig resolveConfigEntity(
        List<ReadinessConfig> activeConfigs,
        String department,
        Integer passingYear
    ) {
        String normDept = department != null ? department.trim().toLowerCase(Locale.ROOT) : "all";
        if (passingYear != null) {
            for (ReadinessConfig cfg : activeConfigs) {
                if (cfg.getDepartment().trim().toLowerCase(Locale.ROOT).equals(normDept)
                    && passingYear.equals(cfg.getTargetPassingYear())) {
                    return cfg;
                }
            }
        }
        for (ReadinessConfig cfg : activeConfigs) {
            if (cfg.getDepartment().trim().toLowerCase(Locale.ROOT).equals(normDept)
                && cfg.getTargetPassingYear() == null) {
                return cfg;
            }
        }
        for (ReadinessConfig cfg : activeConfigs) {
            if (cfg.getDepartment().equalsIgnoreCase("ALL") && cfg.getTargetPassingYear() == null) {
                return cfg;
            }
        }
        return activeConfigs.get(0);
    }

    private static Instant maxInstant(Instant a, Instant b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.isAfter(b) ? a : b;
    }

    public static ReadinessConfigResponse toResponse(ReadinessConfig cfg) {
        return new ReadinessConfigResponse(
            cfg.getId(),
            cfg.getName(),
            cfg.getDepartment(),
            cfg.getTargetPassingYear(),
            cfg.getAptitudeWeight(),
            cfg.getCodingWeight(),
            cfg.getConsistencyWeight(),
            cfg.getMinAptitudeTests(),
            cfg.getMinCodingSolved(),
            cfg.getReadyThresholdScore(),
            cfg.getDevelopingThresholdScore(),
            cfg.isActive(),
            cfg.getCreatedBy(),
            cfg.getCreatedAt(),
            cfg.getUpdatedAt()
        );
    }
}
