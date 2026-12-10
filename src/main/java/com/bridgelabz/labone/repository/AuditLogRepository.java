package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
}
