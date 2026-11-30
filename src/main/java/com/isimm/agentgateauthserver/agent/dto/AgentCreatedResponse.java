package com.isimm.agentgateauthserver.agent.dto;

import java.util.Set;
import java.util.UUID;

public record AgentCreatedResponse(
        UUID id,
        String clientId,
        String clientSecret,
        String name,
        Set<String> scopes
) {
}
