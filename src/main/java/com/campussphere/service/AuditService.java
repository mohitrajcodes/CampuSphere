package com.campussphere.service;

import com.campussphere.entity.AuditLog;
import com.campussphere.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AuditService {

    void log(User actor, String action, String entityType, String entityId, String details, String ipAddress);

    void logAnonymous(String actorEmail, String action, String entityType, String entityId, String details, String ipAddress);

    Page<AuditLog> searchLogs(String action, String search, Pageable pageable);
}
