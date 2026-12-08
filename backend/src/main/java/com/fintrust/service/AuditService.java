package com.fintrust.service;

import com.fintrust.dto.AuditLogResponse;
import com.fintrust.entity.AuditLog;
import com.fintrust.repository.AuditLogRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void log(String actorUsername, String action, String entityType, String entityId, String details) {
        saveLog(actorUsername, action, entityType, entityId, details);
    }

    /**
     * Runs in an isolated transaction so failure audit logs persist even after a rollback.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logIsolated(String actorUsername, String action, String entityType, String entityId, String details) {
        saveLog(actorUsername, action, entityType, entityId, details);
    }

    private void saveLog(String actorUsername, String action, String entityType, String entityId, String details) {
        AuditLog entry = new AuditLog();
        entry.setActorUsername(actorUsername != null ? actorUsername : "SYSTEM");
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setDetails(details != null && details.length() > 500 ? details.substring(0, 500) : details);
        auditLogRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> getAuditLogs(Pageable pageable) {
        return auditLogRepository.findAllByOrderByCreatedAtDesc(pageable)
                .map(a -> new AuditLogResponse(
                        a.getId(),
                        a.getActorUsername(),
                        a.getAction(),
                        a.getEntityType(),
                        a.getEntityId(),
                        a.getDetails(),
                        a.getIpAddress(),
                        a.getCreatedAt()
                ));
    }
}
