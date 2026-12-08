package com.isimm.agentgateauthserver.agent;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.settings.OAuth2TokenFormat;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import org.springframework.stereotype.Service;

import com.isimm.agentgateauthserver.agent.dto.AgentCreatedResponse;
import com.isimm.agentgateauthserver.agent.dto.AgentView;
import com.isimm.agentgateauthserver.agent.dto.CreateAgentRequest;
import com.isimm.agentgateauthserver.config.MutableRegisteredClientRepository;

@Service
public class AgentService {

    private final AgentRepository agentRepository;
    private final MutableRegisteredClientRepository registeredClientRepository;
    private final PasswordEncoder passwordEncoder;

    public AgentService(
            AgentRepository agentRepository,
            MutableRegisteredClientRepository registeredClientRepository,
            PasswordEncoder passwordEncoder) {
        this.agentRepository = agentRepository;
        this.registeredClientRepository = registeredClientRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public AgentCreatedResponse register(CreateAgentRequest request) {
        Set<String> scopes = validatedScopes(request.scopes());
        UUID agentId = UUID.randomUUID();
        String clientId = "agent-" + UUID.randomUUID();
        String rawSecret = UUID.randomUUID().toString();
        String registeredClientId = UUID.randomUUID().toString();

        RegisteredClient.Builder clientBuilder = RegisteredClient.withId(registeredClientId)
                .clientId(clientId)
                .clientSecret(passwordEncoder.encode(rawSecret))
                .clientName(request.name())
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                .tokenSettings(TokenSettings.builder()
                        .accessTokenTimeToLive(Duration.ofMinutes(15))
                        .accessTokenFormat(OAuth2TokenFormat.SELF_CONTAINED)
                        .build());
        scopes.forEach(clientBuilder::scope);

        registeredClientRepository.save(clientBuilder.build());
        Agent agent = new Agent(
                agentId,
                request.name(),
                request.description(),
                registeredClientId,
                clientId,
                Set.copyOf(scopes),
                false);
        agentRepository.save(agent);

        return new AgentCreatedResponse(agentId, clientId, rawSecret, request.name(), agent.scopes());
    }

    public List<AgentView> list() {
        return agentRepository.findAll().stream()
                .map(agent -> new AgentView(
                        agent.id(),
                        agent.clientId(),
                        agent.name(),
                        agent.description(),
                        agent.scopes(),
                        agent.revoked()))
                .toList();
    }

    /**
     * Revoke an agent's client credentials by removing its registered client.
     * The agent stays listed (with {@code revoked=true}) so its approvals remain
     * readable, but it can no longer authenticate. Tokens issued before
     * revocation stay valid until they expire (15 minutes).
     */
    public void revoke(UUID id) {
        Agent agent = requireById(id);
        registeredClientRepository.deleteByClientId(agent.clientId());
        agentRepository.save(new Agent(
                agent.id(),
                agent.name(),
                agent.description(),
                agent.registeredClientId(),
                agent.clientId(),
                agent.scopes(),
                true));
    }

    public Agent requireById(UUID id) {
        return agentRepository.findById(id)
                .orElseThrow(() -> new AgentNotFoundException(id));
    }

    private static Set<String> validatedScopes(List<String> requested) {
        Set<String> scopes = new HashSet<>(requested);
        for (String scope : scopes) {
            if (!AllowedScopes.ALL.contains(scope)) {
                throw new UnknownScopeException("Unknown scope: " + scope);
            }
        }
        return scopes;
    }
}
