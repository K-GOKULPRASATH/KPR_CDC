package com.kpr.pip.compiler.repository;

import com.kpr.pip.compiler.entity.CodingSubmission;
import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import com.kpr.pip.compiler.entity.SubmissionVerdict;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CodingSubmissionRepository extends JpaRepository<CodingSubmission, UUID> {

    boolean existsByProblemId(UUID problemId);

    long countByProblemId(UUID problemId);

    long countByProblemIdAndVerdict(UUID problemId, SubmissionVerdict verdict);

    @EntityGraph(attributePaths = "problem")
    @Query("SELECT s FROM CodingSubmission s WHERE s.id = :submissionId")
    Optional<CodingSubmission> findByIdWithProblem(@Param("submissionId") UUID submissionId);

    @EntityGraph(attributePaths = "problem")
    List<CodingSubmission> findByProblemIdAndStudentIdOrderBySubmittedAtDesc(UUID problemId, UUID studentId);

    @EntityGraph(attributePaths = "problem")
    @Query("""
            SELECT s FROM CodingSubmission s
             WHERE s.studentId = :studentId
               AND (:problemId IS NULL OR s.problem.id = :problemId)
             ORDER BY s.submittedAt DESC
            """)
    Page<CodingSubmission> findByStudentFiltered(
        @Param("studentId") UUID studentId,
        @Param("problemId") UUID problemId,
        Pageable pageable
    );

    @Query("""
            SELECT s FROM CodingSubmission s
             WHERE s.problem.id = :problemId
               AND (:verdict IS NULL OR s.verdict = :verdict)
               AND (:language IS NULL OR s.language = :language)
               AND (:department IS NULL OR LOWER(s.studentDepartment) = LOWER(:department))
               AND (:passingYear IS NULL OR s.studentPassingYear = :passingYear)
            """)
    Page<CodingSubmission> findAdminByProblemFiltered(
        @Param("problemId") UUID problemId,
        @Param("verdict") SubmissionVerdict verdict,
        @Param("language") ProgrammingLanguage language,
        @Param("department") String department,
        @Param("passingYear") Integer passingYear,
        Pageable pageable
    );

    @EntityGraph(attributePaths = "problem")
    Page<CodingSubmission> findBySubmittedAtGreaterThanEqual(Instant submittedSince, Pageable pageable);

    @EntityGraph(attributePaths = "problem")
    @Query("SELECT s FROM CodingSubmission s")
    Page<CodingSubmission> findAllWithProblem(Pageable pageable);
}
