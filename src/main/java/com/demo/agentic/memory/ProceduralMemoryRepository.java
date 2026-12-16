package com.demo.agentic.memory;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProceduralMemoryRepository extends JpaRepository<ProceduralMemoryEntity, Long> {
    Optional<ProceduralMemoryEntity> findByRoutineKey(String routineKey);
}
