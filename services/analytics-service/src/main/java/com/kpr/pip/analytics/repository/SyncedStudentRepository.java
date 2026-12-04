package com.kpr.pip.analytics.repository;

import com.kpr.pip.analytics.entity.SyncedStudent;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyncedStudentRepository extends JpaRepository<SyncedStudent, UUID> {
}
