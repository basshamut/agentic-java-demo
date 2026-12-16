package com.demo.agentic.repository;

import com.demo.agentic.entity.AuditEventEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditEventRepository extends JpaRepository<AuditEventEntity, Long> {
    List<AuditEventEntity> findTop50ByOrderByIdDesc();
    List<AuditEventEntity> findByThreadIdOrderByIdAsc(String threadId);
}
