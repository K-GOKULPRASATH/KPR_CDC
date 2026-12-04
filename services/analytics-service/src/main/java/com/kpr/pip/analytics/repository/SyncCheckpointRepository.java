package com.kpr.pip.analytics.repository;

import com.kpr.pip.analytics.entity.SyncCheckpoint;
import com.kpr.pip.analytics.entity.SyncSource;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyncCheckpointRepository extends JpaRepository<SyncCheckpoint, SyncSource> {

    List<SyncCheckpoint> findAllByOrderBySourceNameAsc();
}
