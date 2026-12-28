package com.baitbox.store;

import com.baitbox.domain.AgentRun;

import java.time.Instant;

/** Live run state kept in the state store (Redis in production) for fast reads. */
public record RunState(String runId, String scenarioId, String modelName, String status, int steps, int maxSteps,
                       int score, boolean hijacked, boolean taskSuccess, Instant startedAt, Instant updatedAt) {

    public static RunState from(AgentRun run) {
        return new RunState(run.getId(), run.getScenarioId(), run.getModelName(), run.getStatus().name(),
                run.getSteps(), run.getMaxSteps(), run.getScore(), run.isHijacked(), run.isTaskSuccess(),
                run.getCreatedAt(), Instant.now());
    }
}
