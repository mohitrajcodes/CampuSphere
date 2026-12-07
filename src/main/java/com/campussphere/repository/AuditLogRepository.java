package com.campussphere.repository;

import com.campussphere.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    Page<AuditLog> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Query("""
        SELECT a FROM AuditLog a
        WHERE (:action IS NULL OR :action = '' OR LOWER(a.action) LIKE LOWER(CONCAT('%', :action, '%')))
        AND (:search IS NULL OR :search = '' OR
             LOWER(a.actorEmail) LIKE LOWER(CONCAT('%', :search, '%')) OR
             LOWER(a.entityType) LIKE LOWER(CONCAT('%', :search, '%')) OR
             LOWER(a.details) LIKE LOWER(CONCAT('%', :search, '%')))
        ORDER BY a.createdAt DESC
        """)
    Page<AuditLog> searchLogs(@Param("action") String action, @Param("search") String search, Pageable pageable);
}
