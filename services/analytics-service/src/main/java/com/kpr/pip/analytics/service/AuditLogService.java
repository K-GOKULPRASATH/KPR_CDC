package com.kpr.pip.analytics.service;

import com.kpr.pip.analytics.dto.response.AnalyticsAuditLogResponse;
import com.kpr.pip.analytics.dto.response.PagedResponse;
import com.kpr.pip.analytics.entity.AnalyticsAuditLog;
import com.kpr.pip.analytics.entity.AuditAction;
import com.kpr.pip.analytics.entity.AuditResourceType;
import com.kpr.pip.analytics.entity.Designation;
import com.kpr.pip.analytics.exception.ForbiddenOperationException;
import com.kpr.pip.analytics.repository.AnalyticsAuditLogRepository;
import com.kpr.pip.analytics.security.AnalyticsUserPrincipal;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditLogService {

    private final AnalyticsAuditLogRepository auditLogRepository;

    public AuditLogService(AnalyticsAuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void record(
        UUID actorId,
        String actorEmail,
        Designation actorDesignation,
        AuditAction action,
        AuditResourceType resourceType,
        String resourceId,
        Map<String, Object> metadata
    ) {
        AnalyticsAuditLog entry = new AnalyticsAuditLog();
        entry.setActorId(actorId);
        entry.setActorEmail(actorEmail);
        entry.setActorDesignation(actorDesignation);
        entry.setAction(action);
        entry.setResourceType(resourceType);
        entry.setResourceId(resourceId);
        entry.setMetadata(metadata != null ? metadata : Map.of());
        auditLogRepository.save(entry);
    }

    @Transactional
    public void record(
        AnalyticsUserPrincipal principal,
        AuditAction action,
        AuditResourceType resourceType,
        String resourceId,
        Map<String, Object> metadata
    ) {
        record(
            principal.getId(),
            principal.getEmail(),
            principal.getDesignation(),
            action,
            resourceType,
            resourceId,
            metadata
        );
    }

    @Transactional(readOnly = true)
    public PagedResponse<AnalyticsAuditLogResponse> listAuditLogs(
        AnalyticsUserPrincipal principal,
        AuditAction action,
        int page,
        int size
    ) {
        if (!principal.canManageConfigsAndAudit()) {
            throw new ForbiddenOperationException(
                "ACCESS_DENIED",
                "Only Director of Placement and Platform Admin can inspect analytics audit logs."
            );
        }

        int boundedPage = Math.max(0, page);
        int boundedSize = Math.min(100, Math.max(1, size));
        Pageable pageable = PageRequest.of(
            boundedPage,
            boundedSize,
            Sort.by(Sort.Direction.DESC, "occurredAt")
        );

        Specification<AnalyticsAuditLog> spec = (root, query, cb) -> action != null
            ? cb.equal(root.get("action"), action)
            : cb.conjunction();

        Page<AnalyticsAuditLog> results = auditLogRepository.findAll(spec, pageable);
        return PagedResponse.from(results.map(log -> new AnalyticsAuditLogResponse(
            log.getId(),
            log.getActorId(),
            log.getActorEmail(),
            log.getActorDesignation(),
            log.getAction(),
            log.getResourceType(),
            log.getResourceId(),
            log.getMetadata(),
            log.getOccurredAt()
        )));
    }
}
