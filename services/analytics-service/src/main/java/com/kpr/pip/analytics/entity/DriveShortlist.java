package com.kpr.pip.analytics.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Auditable candidate eligibility evaluation and pipeline stage for a placement drive.
 */
@Entity
@Table(
    name = "drive_shortlists",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_drive_shortlists_drive_student", columnNames = {"drive_id", "student_id"})
    },
    indexes = {
        @Index(name = "idx_drive_shortlists_drive_stage", columnList = "drive_id, stage"),
        @Index(name = "idx_drive_shortlists_student", columnList = "student_id")
    }
)
public class DriveShortlist {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "drive_id", nullable = false)
    private UUID driveId;

    @Column(name = "student_id", nullable = false)
    private UUID studentId;

    @Column(name = "eligibility_matched", nullable = false)
    private boolean eligibilityMatched = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "stage", nullable = false, length = 30)
    private ShortlistStage stage = ShortlistStage.ELIGIBLE;

    @Column(name = "readiness_score_at_eval", nullable = false, precision = 5, scale = 2)
    private BigDecimal readinessScoreAtEval = BigDecimal.ZERO;

    @Column(name = "aptitude_avg_at_eval", nullable = false, precision = 5, scale = 2)
    private BigDecimal aptitudeAvgAtEval = BigDecimal.ZERO;

    @Column(name = "coding_solved_at_eval", nullable = false)
    private int codingSolvedAtEval;

    @Column(name = "reviewer_notes", length = 500)
    private String reviewerNotes;

    @Column(name = "updated_by", nullable = false)
    private UUID updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public DriveShortlist() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
        if (this.stage == null) {
            this.stage = ShortlistStage.ELIGIBLE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getDriveId() {
        return driveId;
    }

    public void setDriveId(UUID driveId) {
        this.driveId = driveId;
    }

    public UUID getStudentId() {
        return studentId;
    }

    public void setStudentId(UUID studentId) {
        this.studentId = studentId;
    }

    public boolean isEligibilityMatched() {
        return eligibilityMatched;
    }

    public void setEligibilityMatched(boolean eligibilityMatched) {
        this.eligibilityMatched = eligibilityMatched;
    }

    public ShortlistStage getStage() {
        return stage;
    }

    public void setStage(ShortlistStage stage) {
        this.stage = stage;
    }

    public BigDecimal getReadinessScoreAtEval() {
        return readinessScoreAtEval;
    }

    public void setReadinessScoreAtEval(BigDecimal readinessScoreAtEval) {
        this.readinessScoreAtEval = readinessScoreAtEval;
    }

    public BigDecimal getAptitudeAvgAtEval() {
        return aptitudeAvgAtEval;
    }

    public void setAptitudeAvgAtEval(BigDecimal aptitudeAvgAtEval) {
        this.aptitudeAvgAtEval = aptitudeAvgAtEval;
    }

    public int getCodingSolvedAtEval() {
        return codingSolvedAtEval;
    }

    public void setCodingSolvedAtEval(int codingSolvedAtEval) {
        this.codingSolvedAtEval = codingSolvedAtEval;
    }

    public String getReviewerNotes() {
        return reviewerNotes;
    }

    public void setReviewerNotes(String reviewerNotes) {
        this.reviewerNotes = reviewerNotes;
    }

    public UUID getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(UUID updatedBy) {
        this.updatedBy = updatedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
