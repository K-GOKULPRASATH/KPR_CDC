package com.kpr.pip.aptitude.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/**
 * Explicit candidate email assignment mapped to {@code test_assignments}.
 */
@Entity
@Table(
    name = "test_assignments",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_test_assignments_test_email", columnNames = {"test_id", "student_email"})
    },
    indexes = {
        @Index(name = "idx_test_assignments_email", columnList = "student_email")
    }
)
public class TestAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "test_id", nullable = false)
    private TestAssessment test;

    @Column(name = "student_email", nullable = false, length = 255)
    private String studentEmail;

    @Column(name = "assigned_by", nullable = false, updatable = false)
    private UUID assignedBy;

    @Column(name = "assigned_at", nullable = false, updatable = false)
    private Instant assignedAt;

    public TestAssignment() {
    }

    @PrePersist
    protected void onCreate() {
        if (this.studentEmail != null) {
            this.studentEmail = this.studentEmail.trim().toLowerCase(Locale.ROOT);
        }
        if (this.assignedAt == null) {
            this.assignedAt = Instant.now();
        }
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

    public String getStudentEmail() {
        return studentEmail;
    }

    public void setStudentEmail(String studentEmail) {
        this.studentEmail = studentEmail;
    }

    public UUID getAssignedBy() {
        return assignedBy;
    }

    public void setAssignedBy(UUID assignedBy) {
        this.assignedBy = assignedBy;
    }

    public Instant getAssignedAt() {
        return assignedAt;
    }

    public void setAssignedAt(Instant assignedAt) {
        this.assignedAt = assignedAt;
    }
}
