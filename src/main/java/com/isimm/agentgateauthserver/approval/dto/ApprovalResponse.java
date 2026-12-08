package com.isimm.agentgateauthserver.approval.dto;

import java.time.Instant;
import java.util.UUID;

import com.isimm.agentgateauthserver.approval.ApprovalRequest;
import com.isimm.agentgateauthserver.approval.ApprovalStatus;

public record ApprovalResponse(
        UUID id,
        UUID agentId,
        String agentName,
        String action,
        String resourceId,
        String description,
        ApprovalStatus status,
        Instant createdAt,
        String decidedBy,
        Instant decidedAt
) {
    public static ApprovalResponse from(ApprovalRequest request, String agentName) {
        return new ApprovalResponse(
                request.getId(),
                request.getAgentId(),
                agentName,
                request.getAction(),
                request.getResourceId(),
                request.getDescription(),
                request.getStatus(),
                request.getCreatedAt(),
                request.getDecidedBy(),
                request.getDecidedAt());
    }
}
