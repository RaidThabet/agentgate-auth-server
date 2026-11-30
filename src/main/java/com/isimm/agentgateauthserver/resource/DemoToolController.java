package com.isimm.agentgateauthserver.resource;

import java.util.Map;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tools")
public class DemoToolController {

    @GetMapping("/demo")
    public Map<String, Object> demo(@AuthenticationPrincipal Jwt jwt) {
        return Map.of(
                "status", "ok",
                "agent_id", jwt.getClaimAsString("agent_id"),
                "principal_type", jwt.getClaimAsString("principal_type"),
                "scope", jwt.getClaimAsString("scope"));
    }
}
