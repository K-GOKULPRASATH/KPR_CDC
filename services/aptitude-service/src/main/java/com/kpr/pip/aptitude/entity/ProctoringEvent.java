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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Append-only proctoring event log mapped to {@code proctoring_events}.
 */
@Entity
@Table(
    name = "proctoring_events",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_proctoring_events_attempt_client_event",
            columnNames = {"attempt_id", "client_event_id"}
        )
    },
    indexes = {
        @Index(name = "idx_proctoring_events_attempt_occurred", columnList = "attempt_id, occurred_at"),
        @Index(name = "idx_proctoring_events_attempt_severity", columnList = "attempt_id, severity")
    }
)
public class ProctoringEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attempt_id", nullable = false)
    private TestAttempt attempt;

    @Column(name = "client_event_id", nullable = false, updatable = false)
    private UUID clientEventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 50)
    private ProctoringEventType eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 20)
    private ProctoringSeverity severity;

    @Column(name = "strike_number")
    private Integer strikeNumber;

    @Column(name = "detail", nullable = false, length = 500)
    private String detail;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> metadata = new LinkedHashMap<>();

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public ProctoringEvent() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.occurredAt == null) {
            this.occurredAt = now;
        }
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.metadata == null) {
            this.metadata = new LinkedHashMap<>();
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public TestAttempt getAttempt() {
        return attempt;
    }

    public void setAttempt(TestAttempt attempt) {
        this.attempt = attempt;
    }

    public UUID getClientEventId() {
        return clientEventId;
    }

    public void setClientEventId(UUID clientEventId) {
        this.clientEventId = clientEventId;
    }

    public ProctoringEventType getEventType() {
        return eventType;
    }

    public void setEventType(ProctoringEventType eventType) {
        this.eventType = eventType;
    }

    public ProctoringSeverity getSeverity() {
        return severity;
    }

    public void setSeverity(ProctoringSeverity severity) {
        this.severity = severity;
    }

    public Integer getStrikeNumber() {
        return strikeNumber;
    }

    public void setStrikeNumber(Integer strikeNumber) {
        this.strikeNumber = strikeNumber;
    }

    public String getDetail() {
        return detail;
    }

    public void setDetail(String detail) {
        this.detail = detail;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    public void setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(Instant occurredAt) {
        this.occurredAt = occurredAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
