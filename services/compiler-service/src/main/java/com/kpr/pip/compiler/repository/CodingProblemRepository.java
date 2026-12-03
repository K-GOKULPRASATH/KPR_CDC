package com.kpr.pip.compiler.repository;

import com.kpr.pip.compiler.entity.CodingProblem;
import com.kpr.pip.compiler.entity.ProblemDifficulty;
import com.kpr.pip.compiler.entity.ProblemStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CodingProblemRepository extends JpaRepository<CodingProblem, UUID> {

    boolean existsBySlugIgnoreCase(String slug);

    boolean existsBySlugIgnoreCaseAndIdNot(String slug, UUID id);

    @Query("""
            SELECT p FROM CodingProblem p
             WHERE (:status IS NULL OR p.status = :status)
               AND (:difficulty IS NULL OR p.difficulty = :difficulty)
               AND (:department IS NULL OR LOWER(p.department) = LOWER(:department))
               AND (:active IS NULL OR p.active = :active)
            """)
    Page<CodingProblem> findAdminFiltered(
        @Param("status") ProblemStatus status,
        @Param("difficulty") ProblemDifficulty difficulty,
        @Param("department") String department,
        @Param("active") Boolean active,
        Pageable pageable
    );

    @Query("""
            SELECT p FROM CodingProblem p
             WHERE p.status = 'PUBLISHED'
               AND p.active = TRUE
               AND (LOWER(p.department) = 'all' OR LOWER(p.department) = LOWER(:studentDepartment))
               AND (p.targetPassingYear IS NULL OR (:studentPassingYear IS NOT NULL AND p.targetPassingYear = :studentPassingYear))
               AND (:difficulty IS NULL OR p.difficulty = :difficulty)
               AND (:search IS NULL OR LOWER(p.title) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<CodingProblem> findEligibleForStudent(
        @Param("studentDepartment") String studentDepartment,
        @Param("studentPassingYear") Integer studentPassingYear,
        @Param("difficulty") ProblemDifficulty difficulty,
        @Param("search") String search,
        Pageable pageable
    );

    List<CodingProblem> findByStatusAndActiveTrueOrderByCreatedAtDesc(ProblemStatus status);
}
