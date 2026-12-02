package com.kpr.pip.aptitude.entity;

import java.io.Serializable;

/**
 * Persisted MCQ option item stored inside {@code questions.options_json}.
 */
public record QuestionOption(int index, String text) implements Serializable {
}
