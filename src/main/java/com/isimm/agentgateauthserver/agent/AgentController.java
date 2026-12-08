package com.isimm.agentgateauthserver.agent;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.isimm.agentgateauthserver.agent.dto.AgentCreatedResponse;
import com.isimm.agentgateauthserver.agent.dto.AgentView;
import com.isimm.agentgateauthserver.agent.dto.CreateAgentRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/agents")
public class AgentController {

    private final AgentService agentService;

    public AgentController(AgentService agentService) {
        this.agentService = agentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AgentCreatedResponse create(@Valid @RequestBody CreateAgentRequest request) {
        return agentService.register(request);
    }

    @GetMapping
    public List<AgentView> list() {
        return agentService.list();
    }

    @PostMapping("/{id}/revoke")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@PathVariable UUID id) {
        agentService.revoke(id);
    }
}
