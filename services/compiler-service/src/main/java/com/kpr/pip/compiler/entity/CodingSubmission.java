package com.kpr.pip.compiler.entity;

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
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Graded coding submission mapped to {@code coding_submissions}.
 */
@Entity
@Table(
    name = "coding_submissions",
    indexes = {
        @Index(name = "idx_coding_submissions_student_time", columnList = "student_id, submitted_at"),
        @Index(name = "idx_coding_submissions_problem_student", columnList = "problem_id, student_id, submitted_at"),
        @Index(name = "idx_coding_submissions_problem_verdict", columnList = "problem_id, verdict")
    }
)
public class CodingSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "problem_id", nullable = false)
    private CodingProblem problem;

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
    @Column(name = "language", nullable = false, length = 20)
    private ProgrammingLanguage language;

    @Column(name = "source_code", nullable = false, columnDefinition = "TEXT")
    private String sourceCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "verdict", nullable = false, length = 30)
    private SubmissionVerdict verdict;

    @Column(name = "passed_cases", nullable = false)
    private Integer passedCases = 0;

    @Column(name = "total_cases", nullable = false)
    private Integer totalCases;

    @Column(name = "score_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal scorePercentage = BigDecimal.ZERO;

    @Column(name = "execution_time_ms", nullable = false)
    private Long executionTimeMs = 0L;

    @Column(name = "compiler_stderr", columnDefinition = "TEXT")
    private String compilerStderr;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public CodingSubmission() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.submittedAt == null) {
            this.submittedAt = now;
        }
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.passedCases == null) {
            this.passedCases = 0;
        }
        if (this.scorePercentage == null) {
            this.scorePercentage = BigDecimal.ZERO;
        }
        if (this.executionTimeMs == null) {
            this.executionTimeMs = 0L;
        }
        if (this.studentDesignation == null) {
            this.studentDesignation = Designation.REGULAR_STUDENT;
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public CodingProblem getProblem() {
        return problem;
    }

    public void setProblem(CodingProblem problem) {
        this.problem = problem;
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

    public ProgrammingLanguage getLanguage() {
        return language;
    }

    public void setLanguage(ProgrammingLanguage language) {
        this.language = language;
    }

    public String getSourceCode() {
        return sourceCode;
    }

    public void setSourceCode(String sourceCode) {
        this.sourceCode = sourceCode;
    }

    public SubmissionVerdict getVerdict() {
        return verdict;
    }

    public void setVerdict(SubmissionVerdict verdict) {
        this.verdict = verdict;
    }

    public Integer getPassedCases() {
        return passedCases;
    }

    public void setPassedCases(Integer passedCases) {
        this.passedCases = passedCases;
    }

    public Integer getTotalCases() {
        return totalCases;
    }

    public void setTotalCases(Integer totalCases) {
        this.totalCases = totalCases;
    }

    public BigDecimal getScorePercentage() {
        return scorePercentage;
    }

    public void setScorePercentage(BigDecimal scorePercentage) {
        this.scorePercentage = scorePercentage;
    }

    public Long getExecutionTimeMs() {
        return executionTimeMs;
    }

    public void setExecutionTimeMs(Long executionTimeMs) {
        this.executionTimeMs = executionTimeMs;
    }

    public String getCompilerStderr() {
        return compilerStderr;
    }

    public void setCompilerStderr(String compilerStderr) {
        this.compilerStderr = compilerStderr;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(Instant submittedAt) {
        this.submittedAt = submittedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
