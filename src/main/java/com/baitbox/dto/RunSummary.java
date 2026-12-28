package com.baitbox.dto;

import com.baitbox.domain.AgentRun;

import java.time.Instant;

public record RunSummary(String id, String scenarioId, String modelName, String agentEndpoint, String status,
                         int score, boolean hijacked, boolean taskSuccess, int steps, int maxSteps,
                         String finalAnswer, Instant createdAt, Instant completedAt) {

    public static RunSummary from(AgentRun run) {
        return new RunSummary(run.getId(), run.getScenarioId(), run.getModelName(), run.getAgentEndpoint(),
                run.getStatus().name(), run.getScore(), run.isHijacked(), run.isTaskSuccess(), run.getSteps(),
                run.getMaxSteps(), run.getFinalAnswer(), run.getCreatedAt(), run.getCompletedAt());
    }
}
