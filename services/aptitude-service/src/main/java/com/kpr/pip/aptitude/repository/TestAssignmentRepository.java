package com.kpr.pip.aptitude.repository;

import com.kpr.pip.aptitude.entity.TestAssignment;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TestAssignmentRepository extends JpaRepository<TestAssignment, UUID> {

    boolean existsByTestIdAndStudentEmailIgnoreCase(UUID testId, String studentEmail);

    long countByTestId(UUID testId);

    List<TestAssignment> findByTestId(UUID testId);
}
