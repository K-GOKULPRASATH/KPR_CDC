package com.kpr.pip.analytics.repository;

import com.kpr.pip.analytics.entity.AnalyticsAuditLog;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AnalyticsAuditLogRepository
    extends JpaRepository<AnalyticsAuditLog, UUID>, JpaSpecificationExecutor<AnalyticsAuditLog> {
}
