package com.kpr.pip.analytics.repository;

import com.kpr.pip.analytics.entity.ReadinessConfig;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReadinessConfigRepository extends JpaRepository<ReadinessConfig, UUID> {

    List<ReadinessConfig> findByActiveTrueOrderByUpdatedAtDesc();

    Optional<ReadinessConfig> findFirstByDepartmentAndTargetPassingYearAndActiveTrue(
        String department,
        Integer targetPassingYear
    );

    Optional<ReadinessConfig> findFirstByDepartmentAndTargetPassingYearIsNullAndActiveTrue(String department);
}
