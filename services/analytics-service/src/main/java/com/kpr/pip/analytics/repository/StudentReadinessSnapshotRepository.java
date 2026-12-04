package com.kpr.pip.analytics.repository;

import com.kpr.pip.analytics.entity.StudentReadinessSnapshot;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface StudentReadinessSnapshotRepository
    extends JpaRepository<StudentReadinessSnapshot, UUID>, JpaSpecificationExecutor<StudentReadinessSnapshot> {

    List<StudentReadinessSnapshot> findByDepartmentAndPassingYearAndActiveTrue(
        String department,
        Integer passingYear
    );

    List<StudentReadinessSnapshot> findByDepartmentAndActiveTrue(String department);
}
