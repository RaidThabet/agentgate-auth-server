package com.isimm.agentgateauthserver.approval.dto;

import com.isimm.agentgateauthserver.approval.ApprovalStatus;

import jakarta.validation.constraints.NotNull;

public record DecisionRequest(@NotNull ApprovalStatus decision) {
}
