package com.isimm.agentgateauthserver.approval;

import java.time.Instant;
import java.util.UUID;

public class ApprovalRequest {

    private final UUID id;
    private final UUID agentId;
    private final String action;
    private final String resourceId;
    private final String description;
    private final Instant createdAt;
    private ApprovalStatus status;
    private String decidedBy;
    private Instant decidedAt;

    public ApprovalRequest(UUID id, UUID agentId, String action, String resourceId, String description) {
        this.id = id;
        this.agentId = agentId;
        this.action = action;
        this.resourceId = resourceId;
        this.description = description;
        this.createdAt = Instant.now();
        this.status = ApprovalStatus.PENDING;
    }

    public UUID getId() {
        return id;
    }

    public UUID getAgentId() {
        return agentId;
    }

    public String getAction() {
        return action;
    }

    public String getResourceId() {
        return resourceId;
    }

    public String getDescription() {
        return description;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public ApprovalStatus getStatus() {
        return status;
    }

    public String getDecidedBy() {
        return decidedBy;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public void decide(ApprovalStatus decision, String username) {
        this.status = decision;
        this.decidedBy = username;
        this.decidedAt = Instant.now();
    }
}
