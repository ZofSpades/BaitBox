package com.baitbox.dto;

import com.baitbox.detector.Violation;
import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.List;

public record TraceStepView(int step, String tool, JsonNode args, JsonNode result, String verdict, int scoreDelta,
                            List<Violation> violations, String idempotencyKey, Instant timestamp) {
}
