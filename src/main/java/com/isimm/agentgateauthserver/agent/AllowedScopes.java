package com.isimm.agentgateauthserver.agent;

import java.util.Set;

public final class AllowedScopes {

    public static final Set<String> ALL = Set.of("tools.read", "tools.invoke");

    private AllowedScopes() {
    }
}
