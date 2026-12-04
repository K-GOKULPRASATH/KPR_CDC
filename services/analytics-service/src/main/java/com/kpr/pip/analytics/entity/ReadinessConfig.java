package com.kpr.pip.analytics.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Configurable readiness scoring weights and band thresholds.
 */
@Entity
@Table(
    name = "readiness_configs",
    indexes = {
        @Index(name = "idx_readiness_configs_scope", columnList = "department, target_passing_year, is_active")
    }
)
public class ReadinessConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "department", nullable = false, length = 100)
    private String department = "ALL";

    @Column(name = "target_passing_year")
    private Integer targetPassingYear;

    @Column(name = "aptitude_weight", nullable = false, precision = 5, scale = 2)
    private BigDecimal aptitudeWeight = new BigDecimal("45.00");

    @Column(name = "coding_weight", nullable = false, precision = 5, scale = 2)
    private BigDecimal codingWeight = new BigDecimal("45.00");

    @Column(name = "consistency_weight", nullable = false, precision = 5, scale = 2)
    private BigDecimal consistencyWeight = new BigDecimal("10.00");

    @Column(name = "min_aptitude_tests", nullable = false)
    private int minAptitudeTests = 2;

    @Column(name = "min_coding_solved", nullable = false)
    private int minCodingSolved = 5;

    @Column(name = "ready_threshold_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal readyThresholdScore = new BigDecimal("70.00");

    @Column(name = "developing_threshold_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal developingThresholdScore = new BigDecimal("40.00");

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public ReadinessConfig() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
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

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public Integer getTargetPassingYear() {
        return targetPassingYear;
    }

    public void setTargetPassingYear(Integer targetPassingYear) {
        this.targetPassingYear = targetPassingYear;
    }

    public BigDecimal getAptitudeWeight() {
        return aptitudeWeight;
    }

    public void setAptitudeWeight(BigDecimal aptitudeWeight) {
        this.aptitudeWeight = aptitudeWeight;
    }

    public BigDecimal getCodingWeight() {
        return codingWeight;
    }

    public void setCodingWeight(BigDecimal codingWeight) {
        this.codingWeight = codingWeight;
    }

    public BigDecimal getConsistencyWeight() {
        return consistencyWeight;
    }

    public void setConsistencyWeight(BigDecimal consistencyWeight) {
        this.consistencyWeight = consistencyWeight;
    }

    public int getMinAptitudeTests() {
        return minAptitudeTests;
    }

    public void setMinAptitudeTests(int minAptitudeTests) {
        this.minAptitudeTests = minAptitudeTests;
    }

    public int getMinCodingSolved() {
        return minCodingSolved;
    }

    public void setMinCodingSolved(int minCodingSolved) {
        this.minCodingSolved = minCodingSolved;
    }

    public BigDecimal getReadyThresholdScore() {
        return readyThresholdScore;
    }

    public void setReadyThresholdScore(BigDecimal readyThresholdScore) {
        this.readyThresholdScore = readyThresholdScore;
    }

    public BigDecimal getDevelopingThresholdScore() {
        return developingThresholdScore;
    }

    public void setDevelopingThresholdScore(BigDecimal developingThresholdScore) {
        this.developingThresholdScore = developingThresholdScore;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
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
