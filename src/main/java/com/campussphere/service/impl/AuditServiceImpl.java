package com.campussphere.service.impl;

import com.campussphere.entity.AuditLog;
import com.campussphere.entity.User;
import com.campussphere.repository.AuditLogRepository;
import com.campussphere.service.AuditService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditServiceImpl implements AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditServiceImpl(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    @Transactional
    public void log(User actor, String action, String entityType, String entityId, String details, String ipAddress) {
        AuditLog entry = new AuditLog();
        if (actor != null) {
            entry.setActor(actor);
            entry.setActorEmail(actor.getEmail());
            entry.setActorRole(actor.getRole().name());
        }
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setDetails(truncate(details, 1500));
        entry.setIpAddress(ipAddress);
        auditLogRepository.save(entry);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logAnonymous(String actorEmail, String action, String entityType, String entityId, String details, String ipAddress) {
        AuditLog entry = new AuditLog();
        entry.setActorEmail(actorEmail);
        entry.setActorRole("ANONYMOUS");
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setDetails(truncate(details, 1500));
        entry.setIpAddress(ipAddress);
        auditLogRepository.save(entry);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AuditLog> searchLogs(String action, String search, Pageable pageable) {
        return auditLogRepository.searchLogs(action, search, pageable);
    }

    private String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
