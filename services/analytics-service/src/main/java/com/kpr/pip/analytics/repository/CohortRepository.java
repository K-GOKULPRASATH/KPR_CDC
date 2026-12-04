package com.kpr.pip.analytics.repository;

import com.kpr.pip.analytics.entity.Cohort;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CohortRepository extends JpaRepository<Cohort, UUID>, JpaSpecificationExecutor<Cohort> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);
}
