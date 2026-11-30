package com.isimm.agentgateauthserver.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;

import com.isimm.agentgateauthserver.agent.AgentRepository;

@Configuration
public class AgentTokenCustomizer {

    @Bean
    OAuth2TokenCustomizer<JwtEncodingContext> jwtTokenCustomizer(AgentRepository agentRepository) {
        return context -> {
            if (!OAuth2TokenType.ACCESS_TOKEN.equals(context.getTokenType())) {
                return;
            }
            if (!AuthorizationGrantType.CLIENT_CREDENTIALS.equals(context.getAuthorizationGrantType())) {
                return;
            }
            agentRepository.findByRegisteredClientId(context.getRegisteredClient().getId())
                    .ifPresent(agent -> {
                        context.getClaims().claim("principal_type", "agent");
                        context.getClaims().claim("agent_id", agent.id().toString());
                    });
        };
    }
}
