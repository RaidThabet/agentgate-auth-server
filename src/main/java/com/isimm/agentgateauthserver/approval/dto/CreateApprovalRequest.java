package com.isimm.agentgateauthserver.approval.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateApprovalRequest(
        @NotNull UUID agentId,
        @NotBlank String action,
        @NotBlank String resourceId,
        String description
) {
}
