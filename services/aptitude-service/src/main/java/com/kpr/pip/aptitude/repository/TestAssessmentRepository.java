package com.kpr.pip.aptitude.repository;

import com.kpr.pip.aptitude.entity.TestAssessment;
import com.kpr.pip.aptitude.entity.TestStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TestAssessmentRepository extends JpaRepository<TestAssessment, UUID> {

    @Query("""
            SELECT t FROM TestAssessment t
             WHERE (:status IS NULL OR t.status = :status)
               AND (:department IS NULL OR LOWER(t.department) = LOWER(:department))
            """)
    Page<TestAssessment> findFiltered(
        @Param("status") TestStatus status,
        @Param("department") String department,
        Pageable pageable
    );

    List<TestAssessment> findByStatusOrderByCreatedAtDesc(TestStatus status);
}
