package com.isimm.agentgateauthserver.agent;

import java.util.Set;
import java.util.UUID;

public record Agent(
        UUID id,
        String name,
        String description,
        String registeredClientId,
        String clientId,
        Set<String> scopes,
        boolean revoked
) {
}
