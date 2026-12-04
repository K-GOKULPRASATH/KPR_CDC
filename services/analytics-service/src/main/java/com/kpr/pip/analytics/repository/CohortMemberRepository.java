package com.kpr.pip.analytics.repository;

import com.kpr.pip.analytics.entity.CohortMember;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CohortMemberRepository extends JpaRepository<CohortMember, UUID> {

    long countByCohortId(UUID cohortId);

    boolean existsByCohortIdAndStudentId(UUID cohortId, UUID studentId);

    Optional<CohortMember> findByCohortIdAndStudentId(UUID cohortId, UUID studentId);

    List<CohortMember> findByCohortId(UUID cohortId);

    Page<CohortMember> findByCohortId(UUID cohortId, Pageable pageable);

    List<CohortMember> findByStudentId(UUID studentId);

    void deleteByCohortIdAndStudentIdIn(UUID cohortId, List<UUID> studentIds);
}
