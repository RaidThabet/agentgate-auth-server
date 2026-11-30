package com.isimm.agentgateauthserver.agent.dto;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

public record CreateAgentRequest(
        @NotBlank String name,
        String description,
        @NotEmpty List<String> scopes
) {
}
