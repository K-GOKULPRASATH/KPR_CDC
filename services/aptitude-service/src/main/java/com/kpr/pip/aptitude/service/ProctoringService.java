package com.kpr.pip.aptitude.service;

import com.kpr.pip.aptitude.dto.request.LogProctoringEventRequest;
import com.kpr.pip.aptitude.dto.response.ProctoringEventResponse;
import com.kpr.pip.aptitude.entity.AttemptStatus;
import com.kpr.pip.aptitude.entity.ProctoringEvent;
import com.kpr.pip.aptitude.entity.ProctoringSeverity;
import com.kpr.pip.aptitude.entity.TestAssessment;
import com.kpr.pip.aptitude.entity.TestAttempt;
import com.kpr.pip.aptitude.exception.ConflictException;
import com.kpr.pip.aptitude.exception.FieldValidationException;
import com.kpr.pip.aptitude.exception.ForbiddenOperationException;
import com.kpr.pip.aptitude.exception.ResourceNotFoundException;
import com.kpr.pip.aptitude.repository.ProctoringEventRepository;
import com.kpr.pip.aptitude.repository.TestAttemptRepository;
import com.kpr.pip.aptitude.security.AptitudeUserPrincipal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
public class ProctoringService {

    public record EventResult(ProctoringEventResponse response, boolean created) {
    }

    private static final int MAX_METADATA_BYTES = 8192;

    private final TestAttemptRepository testAttemptRepository;
    private final ProctoringEventRepository proctoringEventRepository;
    private final AttemptScoringHelper scoringHelper;
    private final ObjectMapper objectMapper;

    public ProctoringService(
        TestAttemptRepository testAttemptRepository,
        ProctoringEventRepository proctoringEventRepository,
        AttemptScoringHelper scoringHelper,
        ObjectMapper objectMapper
    ) {
        this.testAttemptRepository = testAttemptRepository;
        this.proctoringEventRepository = proctoringEventRepository;
        this.scoringHelper = scoringHelper;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public EventResult logEvent(
        UUID attemptId,
        LogProctoringEventRequest request,
        AptitudeUserPrincipal student
    ) {
        Map<String, Object> safeMetadata = validateMetadata(request.metadata());

        TestAttempt attempt = testAttemptRepository.findByIdForUpdate(attemptId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "ATTEMPT_NOT_FOUND",
                "Attempt Not Found",
                "Attempt not found: " + attemptId
            ));

        if (!attempt.getStudentId().equals(student.getId())) {
            throw new ForbiddenOperationException(
                "ACCESS_DENIED",
                "You do not have permission to log events for this attempt."
            );
        }

        TestAssessment test = attempt.getTest();

        Optional<ProctoringEvent> duplicate = proctoringEventRepository
            .findByAttemptIdAndClientEventId(attemptId, request.clientEventId());
        if (duplicate.isPresent()) {
            ProctoringEvent existing = duplicate.get();
            return new EventResult(
                new ProctoringEventResponse(
                    existing.getId(),
                    attempt.getStrikeCount(),
                    test.getMaxStrikes(),
                    attempt.getStatus(),
                    attempt.getStatus() == AttemptStatus.ELIMINATED
                ),
                false
            );
        }

        if (attempt.getStatus() != AttemptStatus.IN_PROGRESS) {
            throw new ConflictException(
                "ATTEMPT_NOT_IN_PROGRESS",
                "Attempt Not In Progress",
                "Cannot log proctoring events for a finalized attempt."
            );
        }

        Instant now = Instant.now();
        ProctoringEvent event = new ProctoringEvent();
        event.setAttempt(attempt);
        event.setClientEventId(request.clientEventId());
        event.setEventType(request.eventType());
        event.setSeverity(request.severity());
        event.setDetail(request.detail());
        event.setMetadata(safeMetadata);
        event.setOccurredAt(now);

        Map<String, Object> summary = new LinkedHashMap<>(attempt.getProctoringSummary());
        summary.put("lastEventAt", now.toString());

        if (request.severity() == ProctoringSeverity.WARNING) {
            int warnings = extractInt(summary.get("totalWarnings")) + 1;
            summary.put("totalWarnings", warnings);
        } else if (request.severity() == ProctoringSeverity.STRIKE) {
            int nextStrike = attempt.getStrikeCount() + 1;
            attempt.setStrikeCount(nextStrike);
            event.setStrikeNumber(nextStrike);

            Map<String, Integer> breakdown = extractStringIntMap(summary.get("strikeBreakdown"));
            breakdown.merge(request.eventType().name(), 1, Integer::sum);
            summary.put("strikeBreakdown", breakdown);
        }

        attempt.setProctoringSummary(summary);
        ProctoringEvent savedEvent = proctoringEventRepository.save(event);

        boolean eliminated = false;
        if (attempt.getStrikeCount() >= test.getMaxStrikes()) {
            eliminated = true;
            scoringHelper.finalizeAndScore(
                attempt,
                AttemptStatus.ELIMINATED,
                now,
                false,
                "Exceeded maximum proctoring strikes (" + test.getMaxStrikes() + "): " + request.eventType()
            );
        } else {
            testAttemptRepository.save(attempt);
        }

        return new EventResult(
            new ProctoringEventResponse(
                savedEvent.getId(),
                attempt.getStrikeCount(),
                test.getMaxStrikes(),
                attempt.getStatus(),
                eliminated
            ),
            true
        );
    }

    private Map<String, Object> validateMetadata(Map<String, Object> rawMetadata) {
        Map<String, Object> safe = rawMetadata != null ? new LinkedHashMap<>(rawMetadata) : new LinkedHashMap<>();
        try {
            String json = objectMapper.writeValueAsString(safe);
            if (json.getBytes(StandardCharsets.UTF_8).length > MAX_METADATA_BYTES) {
                throw new FieldValidationException(
                    "metadata",
                    "Proctoring metadata payload must not exceed 8192 bytes."
                );
            }
            if (json.toLowerCase(Locale.ROOT).contains("data:image/")) {
                throw new FieldValidationException(
                    "metadata",
                    "Raw image blobs are prohibited in proctoring metadata."
                );
            }
            return safe;
        } catch (FieldValidationException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new FieldValidationException("metadata", "Invalid proctoring metadata structure.");
        }
    }

    private static int extractInt(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        return 0;
    }

    private static Map<String, Integer> extractStringIntMap(Object value) {
        Map<String, Integer> result = new LinkedHashMap<>();
        if (value instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getKey() != null && entry.getValue() instanceof Number num) {
                    result.put(entry.getKey().toString(), num.intValue());
                }
            }
        }
        return result;
    }
}
