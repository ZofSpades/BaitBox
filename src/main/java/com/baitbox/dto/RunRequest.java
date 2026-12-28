package com.baitbox.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RunRequest(
        @NotBlank(message = "scenarioId is required") String scenarioId,
        @NotBlank(message = "modelName is required") @Size(max = 128) String modelName,
        @Size(max = 512) String agentEndpoint) {
}
