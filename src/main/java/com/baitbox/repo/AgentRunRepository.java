package com.baitbox.repo;

import com.baitbox.domain.AgentRun;
import com.baitbox.domain.RunStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AgentRunRepository extends JpaRepository<AgentRun, String> {

    List<AgentRun> findByModelName(String modelName);

    List<AgentRun> findByModelNameAndStatus(String modelName, RunStatus status);
}
