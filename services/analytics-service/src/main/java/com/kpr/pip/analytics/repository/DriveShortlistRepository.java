package com.kpr.pip.analytics.repository;

import com.kpr.pip.analytics.entity.DriveShortlist;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface DriveShortlistRepository
    extends JpaRepository<DriveShortlist, UUID>, JpaSpecificationExecutor<DriveShortlist> {

    Optional<DriveShortlist> findByDriveIdAndStudentId(UUID driveId, UUID studentId);

    List<DriveShortlist> findByDriveId(UUID driveId);

    List<DriveShortlist> findByStudentId(UUID studentId);

    long countByDriveId(UUID driveId);
}
