package com.slms.repository;

import com.slms.domain.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    Page<AuditLog> findAllByOrderByAtDesc(Pageable pageable);

    Page<AuditLog> findByEntityOrderByAtDesc(String entity, Pageable pageable);
}
