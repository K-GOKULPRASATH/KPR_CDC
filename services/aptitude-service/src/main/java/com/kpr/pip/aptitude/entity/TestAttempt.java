package com.kpr.pip.aptitude.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Persistent timed assessment attempt mapped to {@code test_attempts}.
 */
@Entity
@Table(
    name = "test_attempts",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_test_attempts_test_student", columnNames = {"test_id", "student_id"})
    },
    indexes = {
        @Index(name = "idx_test_attempts_student_started", columnList = "student_id, started_at"),
        @Index(name = "idx_test_attempts_test_status", columnList = "test_id, status")
    }
)
public class TestAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "test_id", nullable = false)
    private TestAssessment test;

    @Column(name = "student_id", nullable = false, updatable = false)
    private UUID studentId;

    @Column(name = "student_email", nullable = false, length = 255)
    private String studentEmail;

    @Column(name = "student_department", nullable = false, length = 100)
    private String studentDepartment;

    @Column(name = "student_passing_year")
    private Integer studentPassingYear;

    @Enumerated(EnumType.STRING)
    @Column(name = "student_designation", nullable = false, length = 40)
    private Designation studentDesignation = Designation.REGULAR_STUDENT;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 25)
    private AttemptStatus status = AttemptStatus.IN_PROGRESS;

    @Column(name = "consent_accepted_at", nullable = false)
    private Instant consentAcceptedAt;

    @Column(name = "system_check_passed", nullable = false)
    private boolean systemCheckPassed;

    @Column(name = "room_scan_passed", nullable = false)
    private boolean roomScanPassed;

    @Column(name = "started_at", nullable = false, updatable = false)
    private Instant startedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "strike_count", nullable = false)
    private Integer strikeCount = 0;

    @Column(name = "raw_score", nullable = false, precision = 8, scale = 2)
    private BigDecimal rawScore = BigDecimal.ZERO;

    @Column(name = "max_score", nullable = false, precision = 8, scale = 2)
    private BigDecimal maxScore = BigDecimal.ZERO;

    @Column(name = "percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal percentage = BigDecimal.ZERO;

    @Column(name = "passed", nullable = false)
    private boolean passed;

    @Column(name = "correct_count", nullable = false)
    private Integer correctCount = 0;

    @Column(name = "wrong_count", nullable = false)
    private Integer wrongCount = 0;

    @Column(name = "unanswered_count", nullable = false)
    private Integer unansweredCount = 0;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "proctoring_summary", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> proctoringSummary = new LinkedHashMap<>();

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public TestAttempt() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
        if (this.proctoringSummary == null) {
            this.proctoringSummary = new LinkedHashMap<>();
        }
        if (this.strikeCount == null) {
            this.strikeCount = 0;
        }
        if (this.rawScore == null) {
            this.rawScore = BigDecimal.ZERO;
        }
        if (this.maxScore == null) {
            this.maxScore = BigDecimal.ZERO;
        }
        if (this.percentage == null) {
            this.percentage = BigDecimal.ZERO;
        }
        if (this.correctCount == null) {
            this.correctCount = 0;
        }
        if (this.wrongCount == null) {
            this.wrongCount = 0;
        }
        if (this.unansweredCount == null) {
            this.unansweredCount = 0;
        }
        if (this.studentDesignation == null) {
            this.studentDesignation = Designation.REGULAR_STUDENT;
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

    public TestAssessment getTest() {
        return test;
    }

    public void setTest(TestAssessment test) {
        this.test = test;
    }

    public UUID getStudentId() {
        return studentId;
    }

    public void setStudentId(UUID studentId) {
        this.studentId = studentId;
    }

    public String getStudentEmail() {
        return studentEmail;
    }

    public void setStudentEmail(String studentEmail) {
        this.studentEmail = studentEmail;
    }

    public String getStudentDepartment() {
        return studentDepartment;
    }

    public void setStudentDepartment(String studentDepartment) {
        this.studentDepartment = studentDepartment;
    }

    public Integer getStudentPassingYear() {
        return studentPassingYear;
    }

    public void setStudentPassingYear(Integer studentPassingYear) {
        this.studentPassingYear = studentPassingYear;
    }

    public Designation getStudentDesignation() {
        return studentDesignation;
    }

    public void setStudentDesignation(Designation studentDesignation) {
        this.studentDesignation = studentDesignation;
    }

    public AttemptStatus getStatus() {
        return status;
    }

    public void setStatus(AttemptStatus status) {
        this.status = status;
    }

    public Instant getConsentAcceptedAt() {
        return consentAcceptedAt;
    }

    public void setConsentAcceptedAt(Instant consentAcceptedAt) {
        this.consentAcceptedAt = consentAcceptedAt;
    }

    public boolean isSystemCheckPassed() {
        return systemCheckPassed;
    }

    public void setSystemCheckPassed(boolean systemCheckPassed) {
        this.systemCheckPassed = systemCheckPassed;
    }

    public boolean isRoomScanPassed() {
        return roomScanPassed;
    }

    public void setRoomScanPassed(boolean roomScanPassed) {
        this.roomScanPassed = roomScanPassed;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(Instant submittedAt) {
        this.submittedAt = submittedAt;
    }

    public Integer getStrikeCount() {
        return strikeCount;
    }

    public void setStrikeCount(Integer strikeCount) {
        this.strikeCount = strikeCount;
    }

    public BigDecimal getRawScore() {
        return rawScore;
    }

    public void setRawScore(BigDecimal rawScore) {
        this.rawScore = rawScore;
    }

    public BigDecimal getMaxScore() {
        return maxScore;
    }

    public void setMaxScore(BigDecimal maxScore) {
        this.maxScore = maxScore;
    }

    public BigDecimal getPercentage() {
        return percentage;
    }

    public void setPercentage(BigDecimal percentage) {
        this.percentage = percentage;
    }

    public boolean isPassed() {
        return passed;
    }

    public void setPassed(boolean passed) {
        this.passed = passed;
    }

    public Integer getCorrectCount() {
        return correctCount;
    }

    public void setCorrectCount(Integer correctCount) {
        this.correctCount = correctCount;
    }

    public Integer getWrongCount() {
        return wrongCount;
    }

    public void setWrongCount(Integer wrongCount) {
        this.wrongCount = wrongCount;
    }

    public Integer getUnansweredCount() {
        return unansweredCount;
    }

    public void setUnansweredCount(Integer unansweredCount) {
        this.unansweredCount = unansweredCount;
    }

    public Map<String, Object> getProctoringSummary() {
        return proctoringSummary;
    }

    public void setProctoringSummary(Map<String, Object> proctoringSummary) {
        this.proctoringSummary = proctoringSummary;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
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
