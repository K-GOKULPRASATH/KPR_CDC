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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.UUID;

/**
 * Per-test-case grading snapshot mapped to {@code submission_case_results}.
 */
@Entity
@Table(
    name = "submission_case_results",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_submission_case_results_sub_order", columnNames = {"submission_id", "case_order"})
    },
    indexes = {
        @Index(name = "idx_submission_case_results_submission", columnList = "submission_id, case_order")
    }
)
public class SubmissionCaseResult {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submission_id", nullable = false)
    private CodingSubmission submission;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "test_case_id")
    private CodingTestCase testCase;

    @Column(name = "case_order", nullable = false)
    private Integer caseOrder;

    @Column(name = "is_sample", nullable = false)
    private boolean sample;

    @Column(name = "passed", nullable = false)
    private boolean passed;

    @Enumerated(EnumType.STRING)
    @Column(name = "case_verdict", nullable = false, length = 30)
    private SubmissionVerdict caseVerdict;

    @Column(name = "execution_time_ms", nullable = false)
    private Long executionTimeMs = 0L;

    @Column(name = "actual_stdout", columnDefinition = "TEXT")
    private String actualStdout;

    @Column(name = "stderr", columnDefinition = "TEXT")
    private String stderr;

    public SubmissionCaseResult() {
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public CodingSubmission getSubmission() {
        return submission;
    }

    public void setSubmission(CodingSubmission submission) {
        this.submission = submission;
    }

    public CodingTestCase getTestCase() {
        return testCase;
    }

    public void setTestCase(CodingTestCase testCase) {
        this.testCase = testCase;
    }

    public Integer getCaseOrder() {
        return caseOrder;
    }

    public void setCaseOrder(Integer caseOrder) {
        this.caseOrder = caseOrder;
    }

    public boolean isSample() {
        return sample;
    }

    public void setSample(boolean sample) {
        this.sample = sample;
    }

    public boolean isPassed() {
        return passed;
    }

    public void setPassed(boolean passed) {
        this.passed = passed;
    }

    public SubmissionVerdict getCaseVerdict() {
        return caseVerdict;
    }

    public void setCaseVerdict(SubmissionVerdict caseVerdict) {
        this.caseVerdict = caseVerdict;
    }

    public Long getExecutionTimeMs() {
        return executionTimeMs;
    }

    public void setExecutionTimeMs(Long executionTimeMs) {
        this.executionTimeMs = executionTimeMs;
    }

    public String getActualStdout() {
        return actualStdout;
    }

    public void setActualStdout(String actualStdout) {
        this.actualStdout = actualStdout;
    }

    public String getStderr() {
        return stderr;
    }

    public void setStderr(String stderr) {
        this.stderr = stderr;
    }
}
