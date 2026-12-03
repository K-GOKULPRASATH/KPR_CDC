package com.kpr.pip.compiler.repository;

import com.kpr.pip.compiler.entity.CodingTestCase;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CodingTestCaseRepository extends JpaRepository<CodingTestCase, UUID> {

    List<CodingTestCase> findByProblemIdOrderByDisplayOrderAsc(UUID problemId);

    List<CodingTestCase> findByProblemIdAndSampleTrueOrderByDisplayOrderAsc(UUID problemId);

    Optional<CodingTestCase> findByIdAndProblemId(UUID id, UUID problemId);

    long countByProblemId(UUID problemId);

    long countByProblemIdAndSampleTrue(UUID problemId);

    long countByProblemIdAndSampleFalse(UUID problemId);

    void deleteByProblemId(UUID problemId);
}
