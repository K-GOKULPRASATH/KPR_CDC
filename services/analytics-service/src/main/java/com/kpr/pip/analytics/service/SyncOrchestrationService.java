package com.kpr.pip.analytics.service;

import com.kpr.pip.analytics.dto.internal.UpstreamAttemptSummaryDto;
import com.kpr.pip.analytics.dto.internal.UpstreamPagedResponse;
import com.kpr.pip.analytics.dto.internal.UpstreamSubmissionSummaryDto;
import com.kpr.pip.analytics.dto.internal.UpstreamUserSnapshotDto;
import com.kpr.pip.analytics.dto.response.DataFreshnessDto;
import com.kpr.pip.analytics.dto.response.SourceSyncStatusDto;
import com.kpr.pip.analytics.dto.response.SyncStatusResponse;
import com.kpr.pip.analytics.entity.AuditAction;
import com.kpr.pip.analytics.entity.AuditResourceType;
import com.kpr.pip.analytics.entity.Designation;
import com.kpr.pip.analytics.entity.Role;
import com.kpr.pip.analytics.entity.SyncCheckpoint;
import com.kpr.pip.analytics.entity.SyncSource;
import com.kpr.pip.analytics.entity.SyncStatus;
import com.kpr.pip.analytics.entity.SyncedAptitudeAttempt;
import com.kpr.pip.analytics.entity.SyncedCodingSubmission;
import com.kpr.pip.analytics.entity.SyncedStudent;
import com.kpr.pip.analytics.exception.ForbiddenOperationException;
import com.kpr.pip.analytics.exception.SyncCooldownException;
import com.kpr.pip.analytics.repository.SyncCheckpointRepository;
import com.kpr.pip.analytics.repository.SyncedAptitudeAttemptRepository;
import com.kpr.pip.analytics.repository.SyncedCodingSubmissionRepository;
import com.kpr.pip.analytics.repository.SyncedStudentRepository;
import com.kpr.pip.analytics.security.AnalyticsUserPrincipal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Coordinates single-flight incremental pull syncs across Core Auth, Aptitude, and Compiler services.
 * Keeps HTTP pulls strictly outside database transactions and isolates per-source failures.
 */
@Service
public class SyncOrchestrationService {

    private static final Logger log = LoggerFactory.getLogger(SyncOrchestrationService.class);
    private static final Duration CURSOR_OVERLAP = Duration.ofSeconds(5);

    private final AnalyticsProperties properties;
    private final UpstreamSyncClient upstreamSyncClient;
    private final SyncCheckpointRepository checkpointRepository;
    private final SyncedStudentRepository studentRepository;
    private final SyncedAptitudeAttemptRepository attemptRepository;
    private final SyncedCodingSubmissionRepository submissionRepository;
    private final ReadinessCalculationService readinessCalculationService;
    private final AuditLogService auditLogService;
    private final TransactionTemplate transactionTemplate;

    private final AtomicBoolean syncRunning = new AtomicBoolean(false);
    private volatile Instant lastSyncTriggerAt = Instant.EPOCH;

    public SyncOrchestrationService(
        AnalyticsProperties properties,
        UpstreamSyncClient upstreamSyncClient,
        SyncCheckpointRepository checkpointRepository,
        SyncedStudentRepository studentRepository,
        SyncedAptitudeAttemptRepository attemptRepository,
        SyncedCodingSubmissionRepository submissionRepository,
        ReadinessCalculationService readinessCalculationService,
        AuditLogService auditLogService,
        TransactionTemplate transactionTemplate
    ) {
        this.properties = properties;
        this.upstreamSyncClient = upstreamSyncClient;
        this.checkpointRepository = checkpointRepository;
        this.studentRepository = studentRepository;
        this.attemptRepository = attemptRepository;
        this.submissionRepository = submissionRepository;
        this.readinessCalculationService = readinessCalculationService;
        this.auditLogService = auditLogService;
        this.transactionTemplate = transactionTemplate;
    }

    public SyncStatusResponse getSyncStatus() {
        Instant nextAllowed = lastSyncTriggerAt.plusSeconds(properties.getCooldownSeconds());
        return new SyncStatusResponse(
            syncRunning.get(),
            nextAllowed.isAfter(Instant.now()) ? nextAllowed : Instant.now(),
            buildDataFreshness()
        );
    }

    public DataFreshnessDto buildDataFreshness() {
        List<SyncCheckpoint> checkpoints = checkpointRepository.findAllByOrderBySourceNameAsc();
        List<SourceSyncStatusDto> sources = new ArrayList<>(checkpoints.size());
        Instant latestCompleted = null;
        for (SyncCheckpoint cp : checkpoints) {
            sources.add(new SourceSyncStatusDto(
                cp.getSourceName(),
                cp.getLastSyncStatus(),
                cp.getLastCursorAt(),
                cp.getLastSyncStartedAt(),
                cp.getLastSyncCompletedAt(),
                cp.getRecordsSyncedLastRun(),
                cp.getTotalRecordsSynced(),
                cp.getLastErrorMessage()
            ));
            if (cp.getLastSyncCompletedAt() != null
                && (latestCompleted == null || cp.getLastSyncCompletedAt().isAfter(latestCompleted))) {
                latestCompleted = cp.getLastSyncCompletedAt();
            }
        }
        int thresholdMin = properties.getStaleAfterMinutes();
        boolean stale = latestCompleted == null
            || latestCompleted.plus(Duration.ofMinutes(thresholdMin)).isBefore(Instant.now());
        return new DataFreshnessDto(latestCompleted, stale, thresholdMin, sources);
    }

    public SyncStatusResponse triggerManualSync(AnalyticsUserPrincipal principal, boolean fullResync) {
        if (!principal.canTriggerSync()) {
            throw new ForbiddenOperationException(
                "ACCESS_DENIED",
                "Only Placement Staff, Technical Trainers, and Admins can trigger upstream analytics sync."
            );
        }

        Instant now = Instant.now();
        Instant nextAllowed = lastSyncTriggerAt.plusSeconds(properties.getCooldownSeconds());
        if (nextAllowed.isAfter(now)) {
            long waitSec = Math.max(1L, Duration.between(now, nextAllowed).toSeconds());
            throw new SyncCooldownException(
                waitSec,
                "Analytics sync is in cooldown. Retry after " + waitSec + " seconds."
            );
        }

        if (!syncRunning.compareAndSet(false, true)) {
            throw new SyncCooldownException(
                Math.max(2L, properties.getCooldownSeconds()),
                "An analytics sync is already in progress."
            );
        }

        try {
            lastSyncTriggerAt = Instant.now();
            Map<String, Object> summary = executeAllSources(fullResync);
            auditLogService.record(
                principal,
                AuditAction.SYNC_TRIGGERED,
                AuditResourceType.SYNC,
                "ALL",
                summary
            );
            return getSyncStatus();
        } finally {
            syncRunning.set(false);
        }
    }

    @Scheduled(cron = "${analytics.sync.cron:0 */30 * * * *}")
    public void scheduledSync() {
        if (!properties.isScheduledSyncEnabled()) {
            return;
        }
        if (!syncRunning.compareAndSet(false, true)) {
            return;
        }
        try {
            lastSyncTriggerAt = Instant.now();
            executeAllSources(false);
        } catch (Exception ex) {
            log.warn("Scheduled analytics sync encountered error: {}", ex.getMessage());
        } finally {
            syncRunning.set(false);
        }
    }

    private Map<String, Object> executeAllSources(boolean fullResync) {
        Map<String, Object> result = new HashMap<>();
        result.put("fullResync", fullResync);
        result.put("auth", syncAuthSource(fullResync).name());
        result.put("aptitude", syncAptitudeSource(fullResync).name());
        result.put("compiler", syncCompilerSource(fullResync).name());

        int recalculated = Boolean.TRUE.equals(transactionTemplate.execute(status -> {
            readinessCalculationService.recalculateAllSnapshots();
            return true;
        })) ? 1 : 0;
        result.put("readinessRecalculated", recalculated == 1);
        return result;
    }

    private SyncStatus syncAuthSource(boolean fullResync) {
        SyncCheckpoint cp = loadOrCreateCheckpoint(SyncSource.AUTH);
        Instant startedAt = Instant.now();
        Instant since = (!fullResync && cp.getLastCursorAt() != null)
            ? cp.getLastCursorAt().minus(CURSOR_OVERLAP)
            : null;
        markRunning(cp, startedAt);

        int count = 0;
        Instant maxCursor = cp.getLastCursorAt();
        try {
            int page = 0;
            int totalPages;
            do {
                UpstreamPagedResponse<UpstreamUserSnapshotDto> response = upstreamSyncClient.fetchUsers(
                    since,
                    page,
                    properties.getSyncPageSize()
                );
                List<UpstreamUserSnapshotDto> items = response.content() != null ? response.content() : List.of();
                List<UpstreamUserSnapshotDto> students = items.stream()
                    .filter(u -> u.role() == Role.STUDENT)
                    .toList();
                if (!students.isEmpty()) {
                    Instant syncNow = Instant.now();
                    transactionTemplate.executeWithoutResult(status -> upsertStudents(students, syncNow));
                    count += students.size();
                }
                for (UpstreamUserSnapshotDto u : items) {
                    if (u.updatedAt() != null && (maxCursor == null || u.updatedAt().isAfter(maxCursor))) {
                        maxCursor = u.updatedAt();
                    }
                }
                totalPages = response.totalPages();
                page++;
            } while (page < totalPages);

            markSuccess(cp, maxCursor, count);
            return SyncStatus.SUCCEEDED;
        } catch (Exception ex) {
            log.warn("AUTH sync failed: {}", ex.getMessage());
            markFailed(cp, ex.getMessage(), count);
            return SyncStatus.FAILED;
        }
    }

    private SyncStatus syncAptitudeSource(boolean fullResync) {
        SyncCheckpoint cp = loadOrCreateCheckpoint(SyncSource.APTITUDE);
        Instant startedAt = Instant.now();
        Instant since = (!fullResync && cp.getLastCursorAt() != null)
            ? cp.getLastCursorAt().minus(CURSOR_OVERLAP)
            : null;
        markRunning(cp, startedAt);

        int count = 0;
        Instant maxCursor = cp.getLastCursorAt();
        try {
            int page = 0;
            int totalPages;
            do {
                UpstreamPagedResponse<UpstreamAttemptSummaryDto> response = upstreamSyncClient.fetchAttempts(
                    since,
                    page,
                    properties.getSyncPageSize()
                );
                List<UpstreamAttemptSummaryDto> items = response.content() != null ? response.content() : List.of();
                if (!items.isEmpty()) {
                    Instant syncNow = Instant.now();
                    transactionTemplate.executeWithoutResult(status -> upsertAttempts(items, syncNow));
                    count += items.size();
                    for (UpstreamAttemptSummaryDto item : items) {
                        if (item.updatedAt() != null && (maxCursor == null || item.updatedAt().isAfter(maxCursor))) {
                            maxCursor = item.updatedAt();
                        }
                    }
                }
                totalPages = response.totalPages();
                page++;
            } while (page < totalPages);

            markSuccess(cp, maxCursor, count);
            return SyncStatus.SUCCEEDED;
        } catch (Exception ex) {
            log.warn("APTITUDE sync failed: {}", ex.getMessage());
            markFailed(cp, ex.getMessage(), count);
            return SyncStatus.FAILED;
        }
    }

    private SyncStatus syncCompilerSource(boolean fullResync) {
        SyncCheckpoint cp = loadOrCreateCheckpoint(SyncSource.COMPILER);
        Instant startedAt = Instant.now();
        Instant since = (!fullResync && cp.getLastCursorAt() != null)
            ? cp.getLastCursorAt().minus(CURSOR_OVERLAP)
            : null;
        markRunning(cp, startedAt);

        int count = 0;
        Instant maxCursor = cp.getLastCursorAt();
        try {
            int page = 0;
            int totalPages;
            do {
                UpstreamPagedResponse<UpstreamSubmissionSummaryDto> response = upstreamSyncClient.fetchSubmissions(
                    since,
                    page,
                    properties.getSyncPageSize()
                );
                List<UpstreamSubmissionSummaryDto> items = response.content() != null ? response.content() : List.of();
                if (!items.isEmpty()) {
                    Instant syncNow = Instant.now();
                    transactionTemplate.executeWithoutResult(status -> upsertSubmissions(items, syncNow));
                    count += items.size();
                    for (UpstreamSubmissionSummaryDto item : items) {
                        if (item.submittedAt() != null && (maxCursor == null || item.submittedAt().isAfter(maxCursor))) {
                            maxCursor = item.submittedAt();
                        }
                    }
                }
                totalPages = response.totalPages();
                page++;
            } while (page < totalPages);

            markSuccess(cp, maxCursor, count);
            return SyncStatus.SUCCEEDED;
        } catch (Exception ex) {
            log.warn("COMPILER sync failed: {}", ex.getMessage());
            markFailed(cp, ex.getMessage(), count);
            return SyncStatus.FAILED;
        }
    }

    private void upsertStudents(List<UpstreamUserSnapshotDto> items, Instant syncNow) {
        List<UUID> ids = items.stream().map(UpstreamUserSnapshotDto::id).toList();
        Map<UUID, SyncedStudent> existing = new HashMap<>();
        for (SyncedStudent s : studentRepository.findAllById(ids)) {
            existing.put(s.getStudentId(), s);
        }
        List<SyncedStudent> batch = new ArrayList<>(items.size());
        for (UpstreamUserSnapshotDto dto : items) {
            SyncedStudent entity = existing.getOrDefault(dto.id(), new SyncedStudent());
            entity.setStudentId(dto.id());
            entity.setName(dto.name());
            entity.setEmail(dto.email().trim().toLowerCase(Locale.ROOT));
            entity.setDepartment(dto.department().trim());
            entity.setPassingYear(dto.passingYear());
            Designation designation = dto.designation() == Designation.LATERAL_STUDENT
                ? Designation.LATERAL_STUDENT
                : Designation.REGULAR_STUDENT;
            entity.setDesignation(designation);
            entity.setActive(dto.active());
            entity.setSourceCreatedAt(dto.createdAt() != null ? dto.createdAt() : syncNow);
            entity.setSourceUpdatedAt(dto.updatedAt() != null ? dto.updatedAt() : syncNow);
            entity.setSyncedAt(syncNow);
            batch.add(entity);
        }
        studentRepository.saveAll(batch);
    }

    private void upsertAttempts(List<UpstreamAttemptSummaryDto> items, Instant syncNow) {
        List<UUID> ids = items.stream().map(UpstreamAttemptSummaryDto::attemptId).toList();
        Map<UUID, SyncedAptitudeAttempt> existing = new HashMap<>();
        for (SyncedAptitudeAttempt a : attemptRepository.findAllById(ids)) {
            existing.put(a.getAttemptId(), a);
        }
        List<SyncedAptitudeAttempt> batch = new ArrayList<>(items.size());
        for (UpstreamAttemptSummaryDto dto : items) {
            SyncedAptitudeAttempt entity = existing.getOrDefault(dto.attemptId(), new SyncedAptitudeAttempt());
            entity.setAttemptId(dto.attemptId());
            entity.setTestId(dto.testId());
            entity.setTestTitle(dto.testTitle());
            entity.setTestDepartment(dto.testDepartment());
            entity.setStudentId(dto.studentId());
            entity.setStudentEmail(dto.studentEmail().trim().toLowerCase(Locale.ROOT));
            entity.setStudentDepartment(dto.studentDepartment().trim());
            entity.setStudentPassingYear(dto.studentPassingYear());
            entity.setStatus(dto.status());
            entity.setRawScore(dto.rawScore());
            entity.setMaxScore(dto.maxScore());
            entity.setPercentage(dto.percentage());
            entity.setPassed(dto.passed());
            entity.setStrikeCount(dto.strikeCount());
            entity.setStartedAt(dto.startedAt());
            entity.setSubmittedAt(dto.submittedAt());
            entity.setSourceUpdatedAt(dto.updatedAt() != null ? dto.updatedAt() : syncNow);
            entity.setSyncedAt(syncNow);
            batch.add(entity);
        }
        attemptRepository.saveAll(batch);
    }

    private void upsertSubmissions(List<UpstreamSubmissionSummaryDto> items, Instant syncNow) {
        List<UUID> ids = items.stream().map(UpstreamSubmissionSummaryDto::submissionId).toList();
        Map<UUID, SyncedCodingSubmission> existing = new HashMap<>();
        for (SyncedCodingSubmission s : submissionRepository.findAllById(ids)) {
            existing.put(s.getSubmissionId(), s);
        }
        List<SyncedCodingSubmission> batch = new ArrayList<>(items.size());
        for (UpstreamSubmissionSummaryDto dto : items) {
            SyncedCodingSubmission entity = existing.getOrDefault(dto.submissionId(), new SyncedCodingSubmission());
            entity.setSubmissionId(dto.submissionId());
            entity.setProblemId(dto.problemId());
            entity.setProblemSlug(dto.problemSlug());
            entity.setProblemTitle(dto.problemTitle());
            entity.setDifficulty(dto.difficulty());
            entity.setStudentId(dto.studentId());
            entity.setStudentEmail(dto.studentEmail().trim().toLowerCase(Locale.ROOT));
            entity.setStudentDepartment(dto.studentDepartment().trim());
            entity.setStudentPassingYear(dto.studentPassingYear());
            entity.setLanguage(dto.language());
            entity.setVerdict(dto.verdict());
            entity.setPassedCases(dto.passedCases());
            entity.setTotalCases(dto.totalCases());
            entity.setScorePercentage(dto.scorePercentage());
            entity.setExecutionTimeMs(dto.executionTimeMs());
            entity.setSubmittedAt(dto.submittedAt());
            entity.setSyncedAt(syncNow);
            batch.add(entity);
        }
        submissionRepository.saveAll(batch);
    }

    private SyncCheckpoint loadOrCreateCheckpoint(SyncSource source) {
        return checkpointRepository.findById(source).orElseGet(() -> {
            SyncCheckpoint cp = new SyncCheckpoint();
            cp.setSourceName(source);
            cp.setLastSyncStatus(SyncStatus.NEVER_RUN);
            return checkpointRepository.save(cp);
        });
    }

    private void markRunning(SyncCheckpoint cp, Instant startedAt) {
        transactionTemplate.executeWithoutResult(status -> {
            SyncCheckpoint managed = checkpointRepository.findById(cp.getSourceName()).orElse(cp);
            managed.setLastSyncStartedAt(startedAt);
            managed.setLastSyncStatus(SyncStatus.RUNNING);
            managed.setLastErrorMessage(null);
            checkpointRepository.save(managed);
        });
    }

    private void markSuccess(SyncCheckpoint cp, Instant maxCursor, int count) {
        transactionTemplate.executeWithoutResult(status -> {
            SyncCheckpoint managed = checkpointRepository.findById(cp.getSourceName()).orElse(cp);
            managed.setLastCursorAt(maxCursor);
            managed.setLastSyncCompletedAt(Instant.now());
            managed.setLastSyncStatus(SyncStatus.SUCCEEDED);
            managed.setRecordsSyncedLastRun(count);
            managed.setTotalRecordsSynced(managed.getTotalRecordsSynced() + count);
            managed.setLastErrorMessage(null);
            checkpointRepository.save(managed);
        });
    }

    private void markFailed(SyncCheckpoint cp, String error, int partialCount) {
        String truncated = error != null && error.length() > 490
            ? error.substring(0, 490)
            : (error != null ? error : "Upstream sync failed");
        transactionTemplate.executeWithoutResult(status -> {
            SyncCheckpoint managed = checkpointRepository.findById(cp.getSourceName()).orElse(cp);
            managed.setLastSyncStatus(partialCount > 0 ? SyncStatus.PARTIAL : SyncStatus.FAILED);
            managed.setRecordsSyncedLastRun(partialCount);
            managed.setTotalRecordsSynced(managed.getTotalRecordsSynced() + partialCount);
            managed.setLastErrorMessage(truncated);
            checkpointRepository.save(managed);
        });
    }
}
