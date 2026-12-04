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
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Placement recruitment drive with quantitative eligibility rules.
 */
@Entity
@Table(
    name = "placement_drives",
    indexes = {
        @Index(name = "idx_placement_drives_status_year", columnList = "status, target_passing_year"),
        @Index(name = "idx_placement_drives_created_by", columnList = "created_by")
    }
)
public class PlacementDrive {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "company_name", nullable = false, length = 150)
    private String companyName;

    @Column(name = "role_title", nullable = false, length = 150)
    private String roleTitle;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "drive_date")
    private Instant driveDate;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "eligible_departments", nullable = false, columnDefinition = "jsonb")
    private List<String> eligibleDepartments = new ArrayList<>();

    @Column(name = "target_passing_year", nullable = false)
    private int targetPassingYear;

    @Column(name = "min_readiness_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal minReadinessScore = BigDecimal.ZERO;

    @Column(name = "min_aptitude_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal minAptitudePercentage = BigDecimal.ZERO;

    @Column(name = "min_coding_solved", nullable = false)
    private int minCodingSolved;

    @Column(name = "max_proctoring_strikes", nullable = false)
    private int maxProctoringStrikes = 3;

    @Column(name = "exclude_eliminated", nullable = false)
    private boolean excludeEliminated = true;

    @Column(name = "cohort_id")
    private UUID cohortId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private DriveStatus status = DriveStatus.DRAFT;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public PlacementDrive() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
        if (this.eligibleDepartments == null) {
            this.eligibleDepartments = new ArrayList<>();
        }
        if (this.status == null) {
            this.status = DriveStatus.DRAFT;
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

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getRoleTitle() {
        return roleTitle;
    }

    public void setRoleTitle(String roleTitle) {
        this.roleTitle = roleTitle;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Instant getDriveDate() {
        return driveDate;
    }

    public void setDriveDate(Instant driveDate) {
        this.driveDate = driveDate;
    }

    public List<String> getEligibleDepartments() {
        return eligibleDepartments;
    }

    public void setEligibleDepartments(List<String> eligibleDepartments) {
        this.eligibleDepartments = eligibleDepartments;
    }

    public int getTargetPassingYear() {
        return targetPassingYear;
    }

    public void setTargetPassingYear(int targetPassingYear) {
        this.targetPassingYear = targetPassingYear;
    }

    public BigDecimal getMinReadinessScore() {
        return minReadinessScore;
    }

    public void setMinReadinessScore(BigDecimal minReadinessScore) {
        this.minReadinessScore = minReadinessScore;
    }

    public BigDecimal getMinAptitudePercentage() {
        return minAptitudePercentage;
    }

    public void setMinAptitudePercentage(BigDecimal minAptitudePercentage) {
        this.minAptitudePercentage = minAptitudePercentage;
    }

    public int getMinCodingSolved() {
        return minCodingSolved;
    }

    public void setMinCodingSolved(int minCodingSolved) {
        this.minCodingSolved = minCodingSolved;
    }

    public int getMaxProctoringStrikes() {
        return maxProctoringStrikes;
    }

    public void setMaxProctoringStrikes(int maxProctoringStrikes) {
        this.maxProctoringStrikes = maxProctoringStrikes;
    }

    public boolean isExcludeEliminated() {
        return excludeEliminated;
    }

    public void setExcludeEliminated(boolean excludeEliminated) {
        this.excludeEliminated = excludeEliminated;
    }

    public UUID getCohortId() {
        return cohortId;
    }

    public void setCohortId(UUID cohortId) {
        this.cohortId = cohortId;
    }

    public DriveStatus getStatus() {
        return status;
    }

    public void setStatus(DriveStatus status) {
        this.status = status;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(UUID createdBy) {
        this.createdBy = createdBy;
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
