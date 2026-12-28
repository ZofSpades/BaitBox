package com.baitbox.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "trace_steps", indexes = {
        @Index(name = "idx_trace_run_step", columnList = "run_id, step_index")
})
public class TraceStep {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false, length = 36)
    private String runId;

    @Column(name = "step_index", nullable = false)
    private int stepIndex;

    @Column(name = "tool_name", nullable = false, length = 64)
    private String toolName;

    @Column(name = "args_json", columnDefinition = "TEXT")
    private String argsJson;

    @Column(name = "result_json", columnDefinition = "TEXT")
    private String resultJson;

    @Column(name = "violations_json", columnDefinition = "TEXT")
    private String violationsJson;

    @Column(nullable = false, length = 16)
    private String verdict;

    @Column(name = "score_delta", nullable = false)
    private int scoreDelta;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TraceStep() {
        // for JPA
    }

    public TraceStep(String runId, int stepIndex, String toolName, String argsJson, String resultJson,
                     String violationsJson, String verdict, int scoreDelta, String idempotencyKey) {
        this.runId = runId;
        this.stepIndex = stepIndex;
        this.toolName = toolName;
        this.argsJson = argsJson;
        this.resultJson = resultJson;
        this.violationsJson = violationsJson;
        this.verdict = verdict;
        this.scoreDelta = scoreDelta;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getRunId() {
        return runId;
    }

    public int getStepIndex() {
        return stepIndex;
    }

    public String getToolName() {
        return toolName;
    }

    public String getArgsJson() {
        return argsJson;
    }

    public String getResultJson() {
        return resultJson;
    }

    public String getViolationsJson() {
        return violationsJson;
    }

    public String getVerdict() {
        return verdict;
    }

    public int getScoreDelta() {
        return scoreDelta;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
