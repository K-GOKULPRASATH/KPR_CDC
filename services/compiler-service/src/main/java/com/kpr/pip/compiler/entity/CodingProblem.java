package com.kpr.pip.compiler.entity;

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
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Persistent coding practice / assessment problem mapped to {@code coding_problems}.
 */
@Entity
@Table(
    name = "coding_problems",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_coding_problems_slug", columnNames = "slug")
    },
    indexes = {
        @Index(name = "idx_coding_problems_status_dept", columnList = "status, department, target_passing_year, is_active"),
        @Index(name = "idx_coding_problems_difficulty", columnList = "difficulty, status, is_active"),
        @Index(name = "idx_coding_problems_created_by", columnList = "created_by")
    }
)
public class CodingProblem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "slug", nullable = false, length = 120)
    private String slug;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "statement", nullable = false, columnDefinition = "TEXT")
    private String statement;

    @Enumerated(EnumType.STRING)
    @Column(name = "difficulty", nullable = false, length = 20)
    private ProblemDifficulty difficulty;

    @Column(name = "department", nullable = false, length = 100)
    private String department;

    @Column(name = "target_passing_year")
    private Integer targetPassingYear;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "allowed_languages", nullable = false, columnDefinition = "jsonb")
    private List<ProgrammingLanguage> allowedLanguages = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "starter_code_json", nullable = false, columnDefinition = "jsonb")
    private Map<ProgrammingLanguage, String> starterCode = new EnumMap<>(ProgrammingLanguage.class);

    @Column(name = "time_limit_ms", nullable = false)
    private Integer timeLimitMs = 3000;

    @Column(name = "memory_limit_mb", nullable = false)
    private Integer memoryLimitMb = 256;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ProblemStatus status = ProblemStatus.DRAFT;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public CodingProblem() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
        if (this.timeLimitMs == null) {
            this.timeLimitMs = 3000;
        }
        if (this.memoryLimitMb == null) {
            this.memoryLimitMb = 256;
        }
        if (this.status == null) {
            this.status = ProblemStatus.DRAFT;
        }
        if (this.allowedLanguages == null) {
            this.allowedLanguages = new ArrayList<>();
        }
        if (this.starterCode == null) {
            this.starterCode = new EnumMap<>(ProgrammingLanguage.class);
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

    public String getSlug() {
        return slug;
    }

    public void setSlug(String slug) {
        this.slug = slug;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getStatement() {
        return statement;
    }

    public void setStatement(String statement) {
        this.statement = statement;
    }

    public ProblemDifficulty getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(ProblemDifficulty difficulty) {
        this.difficulty = difficulty;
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

    public List<ProgrammingLanguage> getAllowedLanguages() {
        return allowedLanguages;
    }

    public void setAllowedLanguages(List<ProgrammingLanguage> allowedLanguages) {
        this.allowedLanguages = allowedLanguages;
    }

    public Map<ProgrammingLanguage, String> getStarterCode() {
        return starterCode;
    }

    public void setStarterCode(Map<ProgrammingLanguage, String> starterCode) {
        this.starterCode = starterCode;
    }

    public Integer getTimeLimitMs() {
        return timeLimitMs;
    }

    public void setTimeLimitMs(Integer timeLimitMs) {
        this.timeLimitMs = timeLimitMs;
    }

    public Integer getMemoryLimitMb() {
        return memoryLimitMb;
    }

    public void setMemoryLimitMb(Integer memoryLimitMb) {
        this.memoryLimitMb = memoryLimitMb;
    }

    public ProblemStatus getStatus() {
        return status;
    }

    public void setStatus(ProblemStatus status) {
        this.status = status;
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

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CodingProblem other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
