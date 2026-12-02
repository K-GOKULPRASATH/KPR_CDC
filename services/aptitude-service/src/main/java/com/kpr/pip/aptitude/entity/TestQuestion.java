package com.kpr.pip.aptitude.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Join entity linking {@link TestAssessment} and {@link Question} with display order and mark overrides.
 */
@Entity
@Table(
    name = "test_questions",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_test_questions_order", columnNames = {"test_id", "display_order"})
    },
    indexes = {
        @Index(name = "idx_test_questions_question_id", columnList = "question_id")
    }
)
public class TestQuestion {

    @EmbeddedId
    private TestQuestionId id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("testId")
    @JoinColumn(name = "test_id", nullable = false)
    private TestAssessment test;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("questionId")
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder;

    @Column(name = "marks_override")
    private Integer marksOverride;

    public TestQuestion() {
    }

    public TestQuestion(TestAssessment test, Question question, Integer displayOrder, Integer marksOverride) {
        this.id = new TestQuestionId(test.getId(), question.getId());
        this.test = test;
        this.question = question;
        this.displayOrder = displayOrder;
        this.marksOverride = marksOverride;
    }

    public TestQuestionId getId() {
        return id;
    }

    public void setId(TestQuestionId id) {
        this.id = id;
    }

    public TestAssessment getTest() {
        return test;
    }

    public void setTest(TestAssessment test) {
        this.test = test;
    }

    public Question getQuestion() {
        return question;
    }

    public void setQuestion(Question question) {
        this.question = question;
    }

    public Integer getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(Integer displayOrder) {
        this.displayOrder = displayOrder;
    }

    public Integer getMarksOverride() {
        return marksOverride;
    }

    public void setMarksOverride(Integer marksOverride) {
        this.marksOverride = marksOverride;
    }
}
