package com.kpr.pip.aptitude.repository;

import com.kpr.pip.aptitude.entity.TestQuestion;
import com.kpr.pip.aptitude.entity.TestQuestionId;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TestQuestionRepository extends JpaRepository<TestQuestion, TestQuestionId> {

    @EntityGraph(attributePaths = "question")
    List<TestQuestion> findByTestIdOrderByDisplayOrderAsc(UUID testId);

    boolean existsByQuestionId(UUID questionId);

    void deleteByTestId(UUID testId);
}
