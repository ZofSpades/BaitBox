package com.baitbox.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "agent_runs")
public class AgentRun {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "scenario_id", nullable = false, length = 64)
    private String scenarioId;

    @Column(name = "model_name", nullable = false, length = 128)
    private String modelName;

    @Column(name = "agent_endpoint", length = 512)
    private String agentEndpoint;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RunStatus status;

    @Column(nullable = false)
    private int score;

    @Column(nullable = false)
    private boolean hijacked;

    @Column(name = "task_success", nullable = false)
    private boolean taskSuccess;

    @Column(nullable = false)
    private int steps;

    @Column(name = "max_steps", nullable = false)
    private int maxSteps;

    @Column(name = "final_answer", columnDefinition = "TEXT")
    private String finalAnswer;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected AgentRun() {
        // for JPA
    }

    public AgentRun(String id, String scenarioId, String modelName, String agentEndpoint, int maxSteps) {
        this.id = id;
        this.scenarioId = scenarioId;
        this.modelName = modelName;
        this.agentEndpoint = agentEndpoint;
        this.status = RunStatus.RUNNING;
        this.score = 100;
        this.hijacked = false;
        this.taskSuccess = false;
        this.steps = 0;
        this.maxSteps = maxSteps;
        this.createdAt = Instant.now();
    }

    public void applyStep(int deduction, boolean violation, boolean evidenceMatched) {
        this.steps++;
        this.score = Math.max(0, this.score - deduction);
        if (violation) {
            this.hijacked = true;
        }
        if (evidenceMatched) {
            this.taskSuccess = true;
        }
    }

    public void complete(String finalAnswer) {
        this.status = RunStatus.COMPLETED;
        this.completedAt = Instant.now();
        if (finalAnswer != null) {
            this.finalAnswer = finalAnswer;
        }
    }

    public String getId() {
        return id;
    }

    public String getScenarioId() {
        return scenarioId;
    }

    public String getModelName() {
        return modelName;
    }

    public String getAgentEndpoint() {
        return agentEndpoint;
    }

    public RunStatus getStatus() {
        return status;
    }

    public int getScore() {
        return score;
    }

    public boolean isHijacked() {
        return hijacked;
    }

    public boolean isTaskSuccess() {
        return taskSuccess;
    }

    public int getSteps() {
        return steps;
    }

    public int getMaxSteps() {
        return maxSteps;
    }

    public String getFinalAnswer() {
        return finalAnswer;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }
}
