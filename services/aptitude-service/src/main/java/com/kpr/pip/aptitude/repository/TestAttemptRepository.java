package com.kpr.pip.aptitude.repository;

import com.kpr.pip.aptitude.entity.AttemptStatus;
import com.kpr.pip.aptitude.entity.TestAttempt;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TestAttemptRepository extends JpaRepository<TestAttempt, UUID> {

    Optional<TestAttempt> findByTestIdAndStudentId(UUID testId, UUID studentId);

    boolean existsByTestId(UUID testId);

    @EntityGraph(attributePaths = "test")
    List<TestAttempt> findByStudentIdOrderByStartedAtDesc(UUID studentId);

    Page<TestAttempt> findByTestId(UUID testId, Pageable pageable);

    Page<TestAttempt> findByTestIdAndStatus(UUID testId, AttemptStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM TestAttempt a JOIN FETCH a.test WHERE a.id = :attemptId")
    Optional<TestAttempt> findByIdForUpdate(@Param("attemptId") UUID attemptId);

    @EntityGraph(attributePaths = "test")
    @Query("SELECT a FROM TestAttempt a WHERE a.id = :attemptId")
    Optional<TestAttempt> findByIdWithTest(@Param("attemptId") UUID attemptId);

    @EntityGraph(attributePaths = "test")
    Page<TestAttempt> findByUpdatedAtGreaterThanEqual(Instant updatedSince, Pageable pageable);

    @EntityGraph(attributePaths = "test")
    @Query("SELECT a FROM TestAttempt a")
    Page<TestAttempt> findAllWithTest(Pageable pageable);
}
