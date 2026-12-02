package com.kpr.pip.aptitude.repository;

import com.kpr.pip.aptitude.entity.Difficulty;
import com.kpr.pip.aptitude.entity.Question;
import com.kpr.pip.aptitude.entity.QuestionCategory;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuestionRepository extends JpaRepository<Question, UUID> {

    @Query("""
            SELECT q FROM Question q
             WHERE (:category IS NULL OR q.category = :category)
               AND (:difficulty IS NULL OR q.difficulty = :difficulty)
               AND (:active IS NULL OR q.active = :active)
            """)
    Page<Question> findFiltered(
        @Param("category") QuestionCategory category,
        @Param("difficulty") Difficulty difficulty,
        @Param("active") Boolean active,
        Pageable pageable
    );
}
