package com.isimm.agentgateauthserver.approval;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.stereotype.Service;

import com.isimm.agentgateauthserver.agent.AgentService;
import com.isimm.agentgateauthserver.approval.dto.ApprovalResponse;
import com.isimm.agentgateauthserver.approval.dto.CreateApprovalRequest;
import com.isimm.agentgateauthserver.approval.dto.DecisionRequest;

@Service
public class ApprovalService {

    private final ConcurrentMap<UUID, ApprovalRequest> store = new ConcurrentHashMap<>();
    private final AgentService agentService;

    public ApprovalService(AgentService agentService) {
        this.agentService = agentService;
    }

    public ApprovalResponse create(CreateApprovalRequest request) {
        agentService.requireById(request.agentId());
        ApprovalRequest approval = new ApprovalRequest(
                UUID.randomUUID(),
                request.agentId(),
                request.action(),
                request.resourceId(),
                request.description());
        store.put(approval.getId(), approval);
        return ApprovalResponse.from(approval);
    }

    public ApprovalResponse get(UUID id) {
        return ApprovalResponse.from(require(id));
    }

    public List<ApprovalResponse> list(ApprovalStatus status) {
        return store.values().stream()
                .filter(approval -> status == null || approval.getStatus() == status)
                .sorted(Comparator.comparing(ApprovalRequest::getCreatedAt).reversed())
                .map(ApprovalResponse::from)
                .toList();
    }

    public ApprovalResponse decide(UUID id, DecisionRequest request, String username) {
        ApprovalStatus decision = request.decision();
        if (decision != ApprovalStatus.APPROVED && decision != ApprovalStatus.REJECTED) {
            throw new InvalidDecisionException("Decision must be APPROVED or REJECTED");
        }
        ApprovalRequest approval = require(id);
        synchronized (approval) {
            if (approval.getStatus() != ApprovalStatus.PENDING) {
                throw new ApprovalAlreadyDecidedException("Approval request is already " + approval.getStatus());
            }
            approval.decide(decision, username);
        }
        return ApprovalResponse.from(approval);
    }

    private ApprovalRequest require(UUID id) {
        ApprovalRequest approval = store.get(id);
        if (approval == null) {
            throw new ApprovalNotFoundException(id);
        }
        return approval;
    }
}
