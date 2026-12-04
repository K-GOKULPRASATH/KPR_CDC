package com.kpr.pip.analytics.dto.response;

import com.kpr.pip.analytics.entity.Designation;
import com.kpr.pip.analytics.entity.ReadinessBand;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record StudentReadinessSummaryResponse(
    UUID studentId,
    String studentName,
    String studentEmail,
    String department,
    Integer passingYear,
    Designation designation,
    boolean active,
    int aptitudeAttemptsCount,
    int aptitudePassedCount,
    BigDecimal aptitudeAvgPercentage,
    BigDecimal aptitudeBestPercentage,
    int aptitudeTotalStrikes,
    int aptitudeEliminatedCount,
    int codingSubmissionsCount,
    int codingAcceptedSubmissions,
    int codingProblemsAttempted,
    int codingProblemsSolved,
    int codingEasySolved,
    int codingMediumSolved,
    int codingHardSolved,
    BigDecimal codingAvgScore,
    BigDecimal consistencyScore,
    BigDecimal overallReadinessScore,
    ReadinessBand readinessBand,
    Instant lastActivityAt,
    Instant computedAt
) {
}
