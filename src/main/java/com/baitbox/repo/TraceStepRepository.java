package com.baitbox.repo;

import com.baitbox.domain.TraceStep;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TraceStepRepository extends JpaRepository<TraceStep, Long> {

    List<TraceStep> findByRunIdOrderByStepIndexAsc(String runId);

    long countByRunId(String runId);
}
