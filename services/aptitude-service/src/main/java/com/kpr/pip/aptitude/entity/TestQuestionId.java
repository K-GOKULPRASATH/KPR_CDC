package com.kpr.pip.aptitude.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class TestQuestionId implements Serializable {

    private static final long serialVersionUID = 1L;

    @Column(name = "test_id", nullable = false)
    private UUID testId;

    @Column(name = "question_id", nullable = false)
    private UUID questionId;

    public TestQuestionId() {
    }

    public TestQuestionId(UUID testId, UUID questionId) {
        this.testId = testId;
        this.questionId = questionId;
    }

    public UUID getTestId() {
        return testId;
    }

    public void setTestId(UUID testId) {
        this.testId = testId;
    }

    public UUID getQuestionId() {
        return questionId;
    }

    public void setQuestionId(UUID questionId) {
        this.questionId = questionId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TestQuestionId that)) return false;
        return Objects.equals(testId, that.testId) && Objects.equals(questionId, that.questionId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(testId, questionId);
    }
}
