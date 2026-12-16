package com.demo.agentic.repository;

import com.demo.agentic.entity.CheckpointEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CheckpointRepository extends JpaRepository<CheckpointEntity, Long> {

    Optional<CheckpointEntity> findTopByThreadIdOrderByIdDesc(String threadId);

    List<CheckpointEntity> findByThreadIdOrderByIdAsc(String threadId);

    Optional<CheckpointEntity> findTopByThreadIdAndStepOrderByIdDesc(String threadId, int step);
}
