package com.demo.agentic.repository;

import com.demo.agentic.entity.BlackboardEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlackboardRepository extends JpaRepository<BlackboardEntity, String> {
}
