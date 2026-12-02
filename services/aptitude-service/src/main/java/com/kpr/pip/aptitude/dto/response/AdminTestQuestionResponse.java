package com.kpr.pip.aptitude.dto.response;

import com.kpr.pip.aptitude.entity.TestQuestion;
import java.util.UUID;

public record AdminTestQuestionResponse(
    UUID questionId,
    int displayOrder,
    Integer marksOverride,
    AdminQuestionResponse question
) {
    public static AdminTestQuestionResponse from(TestQuestion tq) {
        return new AdminTestQuestionResponse(
            tq.getQuestion().getId(),
            tq.getDisplayOrder(),
            tq.getMarksOverride(),
            AdminQuestionResponse.from(tq.getQuestion())
        );
    }
}
