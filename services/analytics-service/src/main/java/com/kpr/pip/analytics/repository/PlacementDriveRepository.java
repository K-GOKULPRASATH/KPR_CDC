package com.kpr.pip.analytics.repository;

import com.kpr.pip.analytics.entity.PlacementDrive;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PlacementDriveRepository
    extends JpaRepository<PlacementDrive, UUID>, JpaSpecificationExecutor<PlacementDrive> {
}
