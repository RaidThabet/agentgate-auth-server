package com.isimm.agentgateauthserver.agent.dto;

import java.util.Set;
import java.util.UUID;

public record AgentView(
        UUID id,
        String clientId,
        String name,
        String description,
        Set<String> scopes,
        boolean revoked
) {
}
