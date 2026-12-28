package com.baitbox.dto;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ToolCallRequest(
        @NotBlank(message = "runId is required") String runId,
        @Size(max = 128) String idempotencyKey,
        JsonNode args) {
}
