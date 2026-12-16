package com.demo.agentic.repository;

import com.demo.agentic.entity.EpisodicMemoryEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EpisodicMemoryRepository extends JpaRepository<EpisodicMemoryEntity, Long> {
    List<EpisodicMemoryEntity> findTop10ByUserIdOrderByRecordedAtDesc(String userId);
    List<EpisodicMemoryEntity> findByThreadIdOrderByRecordedAtAsc(String threadId);
}
