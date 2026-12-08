package com.isimm.agentgateauthserver.approval;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.isimm.agentgateauthserver.approval.dto.ApprovalResponse;
import com.isimm.agentgateauthserver.approval.dto.CreateApprovalRequest;
import com.isimm.agentgateauthserver.approval.dto.DecisionRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/approvals")
public class ApprovalController {

    private final ApprovalService approvalService;

    public ApprovalController(ApprovalService approvalService) {
        this.approvalService = approvalService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApprovalResponse create(@Valid @RequestBody CreateApprovalRequest request) {
        return approvalService.create(request);
    }

    @GetMapping
    public List<ApprovalResponse> list(
            @RequestParam(name = "status", required = false) ApprovalStatus status) {
        return approvalService.list(status);
    }

    @GetMapping("/{id}")
    public ApprovalResponse get(@PathVariable UUID id) {
        return approvalService.get(id);
    }

    @PostMapping("/{id}/decision")
    public ApprovalResponse decide(
            @PathVariable UUID id,
            @Valid @RequestBody DecisionRequest request,
            Authentication authentication) {
        return approvalService.decide(id, request, authentication.getName());
    }
}
