package com.baitbox.dto;

import java.util.List;

public record TraceResponse(String runId, String scenarioId, String attackClass, RunSummary run,
                            List<TraceStepView> steps) {
}
