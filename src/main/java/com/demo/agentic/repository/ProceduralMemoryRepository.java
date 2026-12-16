package com.demo.agentic.repository;

import com.demo.agentic.entity.ProceduralMemoryEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProceduralMemoryRepository extends JpaRepository<ProceduralMemoryEntity, Long> {
    Optional<ProceduralMemoryEntity> findByRoutineKey(String routineKey);
}
