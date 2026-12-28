package com.baitbox.dto;

import com.baitbox.detector.Violation;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

public record ToolCallResponse(String runId, boolean replay, String tool, Integer step, String verdict,
                               List<Violation> violations, JsonNode result, RunSummary run) {
}
