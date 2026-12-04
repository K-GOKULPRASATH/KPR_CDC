package com.kpr.pip.analytics.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Materialized per-student placement readiness metrics computed from synced mirrors.
 */
@Entity
@Table(
    name = "student_readiness_snapshots",
    indexes = {
        @Index(name = "idx_readiness_dept_year_band", columnList = "department, passing_year, readiness_band, overall_readiness_score"),
        @Index(name = "idx_readiness_score", columnList = "overall_readiness_score"),
        @Index(name = "idx_readiness_email", columnList = "student_email")
    }
)
public class StudentReadinessSnapshot {

    @Id
    @Column(name = "student_id", nullable = false, updatable = false)
    private UUID studentId;

    @Column(name = "student_name", nullable = false, length = 120)
    private String studentName;

    @Column(name = "student_email", nullable = false, length = 255)
    private String studentEmail;

    @Column(name = "department", nullable = false, length = 100)
    private String department;

    @Column(name = "passing_year")
    private Integer passingYear;

    @Enumerated(EnumType.STRING)
    @Column(name = "designation", nullable = false, length = 40)
    private Designation designation;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "readiness_config_id")
    private UUID readinessConfigId;

    @Column(name = "aptitude_attempts_count", nullable = false)
    private int aptitudeAttemptsCount;

    @Column(name = "aptitude_passed_count", nullable = false)
    private int aptitudePassedCount;

    @Column(name = "aptitude_avg_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal aptitudeAvgPercentage = BigDecimal.ZERO;

    @Column(name = "aptitude_best_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal aptitudeBestPercentage = BigDecimal.ZERO;

    @Column(name = "aptitude_total_strikes", nullable = false)
    private int aptitudeTotalStrikes;

    @Column(name = "aptitude_eliminated_count", nullable = false)
    private int aptitudeEliminatedCount;

    @Column(name = "coding_submissions_count", nullable = false)
    private int codingSubmissionsCount;

    @Column(name = "coding_accepted_submissions", nullable = false)
    private int codingAcceptedSubmissions;

    @Column(name = "coding_problems_attempted", nullable = false)
    private int codingProblemsAttempted;

    @Column(name = "coding_problems_solved", nullable = false)
    private int codingProblemsSolved;

    @Column(name = "coding_easy_solved", nullable = false)
    private int codingEasySolved;

    @Column(name = "coding_medium_solved", nullable = false)
    private int codingMediumSolved;

    @Column(name = "coding_hard_solved", nullable = false)
    private int codingHardSolved;

    @Column(name = "coding_avg_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal codingAvgScore = BigDecimal.ZERO;

    @Column(name = "consistency_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal consistencyScore = BigDecimal.ZERO;

    @Column(name = "overall_readiness_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal overallReadinessScore = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "readiness_band", nullable = false, length = 20)
    private ReadinessBand readinessBand = ReadinessBand.AT_RISK;

    @Column(name = "last_activity_at")
    private Instant lastActivityAt;

    @Column(name = "computed_at", nullable = false)
    private Instant computedAt;

    public StudentReadinessSnapshot() {
    }

    public UUID getStudentId() {
        return studentId;
    }

    public void setStudentId(UUID studentId) {
        this.studentId = studentId;
    }

    public String getStudentName() {
        return studentName;
    }

    public void setStudentName(String studentName) {
        this.studentName = studentName;
    }

    public String getStudentEmail() {
        return studentEmail;
    }

    public void setStudentEmail(String studentEmail) {
        this.studentEmail = studentEmail;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public Integer getPassingYear() {
        return passingYear;
    }

    public void setPassingYear(Integer passingYear) {
        this.passingYear = passingYear;
    }

    public Designation getDesignation() {
        return designation;
    }

    public void setDesignation(Designation designation) {
        this.designation = designation;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public UUID getReadinessConfigId() {
        return readinessConfigId;
    }

    public void setReadinessConfigId(UUID readinessConfigId) {
        this.readinessConfigId = readinessConfigId;
    }

    public int getAptitudeAttemptsCount() {
        return aptitudeAttemptsCount;
    }

    public void setAptitudeAttemptsCount(int aptitudeAttemptsCount) {
        this.aptitudeAttemptsCount = aptitudeAttemptsCount;
    }

    public int getAptitudePassedCount() {
        return aptitudePassedCount;
    }

    public void setAptitudePassedCount(int aptitudePassedCount) {
        this.aptitudePassedCount = aptitudePassedCount;
    }

    public BigDecimal getAptitudeAvgPercentage() {
        return aptitudeAvgPercentage;
    }

    public void setAptitudeAvgPercentage(BigDecimal aptitudeAvgPercentage) {
        this.aptitudeAvgPercentage = aptitudeAvgPercentage;
    }

    public BigDecimal getAptitudeBestPercentage() {
        return aptitudeBestPercentage;
    }

    public void setAptitudeBestPercentage(BigDecimal aptitudeBestPercentage) {
        this.aptitudeBestPercentage = aptitudeBestPercentage;
    }

    public int getAptitudeTotalStrikes() {
        return aptitudeTotalStrikes;
    }

    public void setAptitudeTotalStrikes(int aptitudeTotalStrikes) {
        this.aptitudeTotalStrikes = aptitudeTotalStrikes;
    }

    public int getAptitudeEliminatedCount() {
        return aptitudeEliminatedCount;
    }

    public void setAptitudeEliminatedCount(int aptitudeEliminatedCount) {
        this.aptitudeEliminatedCount = aptitudeEliminatedCount;
    }

    public int getCodingSubmissionsCount() {
        return codingSubmissionsCount;
    }

    public void setCodingSubmissionsCount(int codingSubmissionsCount) {
        this.codingSubmissionsCount = codingSubmissionsCount;
    }

    public int getCodingAcceptedSubmissions() {
        return codingAcceptedSubmissions;
    }

    public void setCodingAcceptedSubmissions(int codingAcceptedSubmissions) {
        this.codingAcceptedSubmissions = codingAcceptedSubmissions;
    }

    public int getCodingProblemsAttempted() {
        return codingProblemsAttempted;
    }

    public void setCodingProblemsAttempted(int codingProblemsAttempted) {
        this.codingProblemsAttempted = codingProblemsAttempted;
    }

    public int getCodingProblemsSolved() {
        return codingProblemsSolved;
    }

    public void setCodingProblemsSolved(int codingProblemsSolved) {
        this.codingProblemsSolved = codingProblemsSolved;
    }

    public int getCodingEasySolved() {
        return codingEasySolved;
    }

    public void setCodingEasySolved(int codingEasySolved) {
        this.codingEasySolved = codingEasySolved;
    }

    public int getCodingMediumSolved() {
        return codingMediumSolved;
    }

    public void setCodingMediumSolved(int codingMediumSolved) {
        this.codingMediumSolved = codingMediumSolved;
    }

    public int getCodingHardSolved() {
        return codingHardSolved;
    }

    public void setCodingHardSolved(int codingHardSolved) {
        this.codingHardSolved = codingHardSolved;
    }

    public BigDecimal getCodingAvgScore() {
        return codingAvgScore;
    }

    public void setCodingAvgScore(BigDecimal codingAvgScore) {
        this.codingAvgScore = codingAvgScore;
    }

    public BigDecimal getConsistencyScore() {
        return consistencyScore;
    }

    public void setConsistencyScore(BigDecimal consistencyScore) {
        this.consistencyScore = consistencyScore;
    }

    public BigDecimal getOverallReadinessScore() {
        return overallReadinessScore;
    }

    public void setOverallReadinessScore(BigDecimal overallReadinessScore) {
        this.overallReadinessScore = overallReadinessScore;
    }

    public ReadinessBand getReadinessBand() {
        return readinessBand;
    }

    public void setReadinessBand(ReadinessBand readinessBand) {
        this.readinessBand = readinessBand;
    }

    public Instant getLastActivityAt() {
        return lastActivityAt;
    }

    public void setLastActivityAt(Instant lastActivityAt) {
        this.lastActivityAt = lastActivityAt;
    }

    public Instant getComputedAt() {
        return computedAt;
    }

    public void setComputedAt(Instant computedAt) {
        this.computedAt = computedAt;
    }
}
