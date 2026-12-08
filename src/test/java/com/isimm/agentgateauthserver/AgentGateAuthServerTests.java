package com.isimm.agentgateauthserver;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.isimm.agentgateauthserver.agent.dto.AgentCreatedResponse;
import com.isimm.agentgateauthserver.agent.dto.CreateAgentRequest;

@SpringBootTest
@AutoConfigureMockMvc
class AgentGateAuthServerTests {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    JwtDecoder jwtDecoder;

    @Test
    void contextLoads() {
    }

    @Test
    void authorizationServerMetadataIsPublished() throws Exception {
        mockMvc.perform(get("/.well-known/oauth-authorization-server"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token_endpoint").value("http://localhost/oauth2/token"))
                .andExpect(jsonPath("$.jwks_uri").value("http://localhost/oauth2/jwks"));
    }

    @Test
    void jwksEndpointResponds() throws Exception {
        mockMvc.perform(get("/oauth2/jwks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys").isArray())
                .andExpect(jsonPath("$.keys[0].kty").value("RSA"));
    }

    @Test
    void adminCanRegisterAgent() throws Exception {
        mockMvc.perform(post("/api/admin/agents")
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateAgentRequest(
                                "calendar-agent",
                                "Demo agent for calendar tools",
                                List.of("tools.read", "tools.invoke")))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.clientId").isNotEmpty())
                .andExpect(jsonPath("$.clientSecret").isNotEmpty())
                .andExpect(jsonPath("$.name").value("calendar-agent"))
                .andExpect(jsonPath("$.scopes").isArray());
    }

    @Test
    void nonAdminCannotRegisterAgent() throws Exception {
        mockMvc.perform(post("/api/admin/agents")
                        .with(user("approver").roles("APPROVER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateAgentRequest(
                                "blocked",
                                "nope",
                                List.of("tools.read")))))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousCannotRegisterAgent() throws Exception {
        mockMvc.perform(post("/api/admin/agents")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateAgentRequest(
                                "blocked",
                                "nope",
                                List.of("tools.read")))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unknownScopeIsRejectedOnRegistration() throws Exception {
        mockMvc.perform(post("/api/admin/agents")
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateAgentRequest(
                                "bad-scope-agent",
                                "nope",
                                List.of("tools.read", "admin.superuser")))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listAgentsDoesNotReturnSecrets() throws Exception {
        registerAgent("list-agent", List.of("tools.read"));

        mockMvc.perform(get("/api/admin/agents").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].clientSecret").doesNotExist())
                .andExpect(jsonPath("$[0].clientId").isNotEmpty());
    }

    @Test
    void registeredAgentCanObtainTokenAndJwtContainsAgentClaims() throws Exception {
        AgentCreatedResponse agent = registerAgent("token-agent", List.of("tools.read", "tools.invoke"));

        String token = requestToken(agent.clientId(), agent.clientSecret(), "tools.read tools.invoke");
        Jwt jwt = jwtDecoder.decode(token);

        assertThat(jwt.getClaimAsString("principal_type")).isEqualTo("agent");
        assertThat(jwt.getClaimAsString("agent_id")).isEqualTo(agent.id().toString());
        assertThat(jwt.getClaimAsStringList("scope")).contains("tools.read", "tools.invoke");
    }

    @Test
    void invalidClientSecretIsRejected() throws Exception {
        AgentCreatedResponse agent = registerAgent("bad-secret-agent", List.of("tools.read"));

        mockMvc.perform(post("/oauth2/token")
                        .with(httpBasic(agent.clientId(), "wrong-secret"))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "client_credentials")
                        .param("scope", "tools.read"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unregisteredScopeIsRejectedAtTokenEndpoint() throws Exception {
        AgentCreatedResponse agent = registerAgent("scope-token-agent", List.of("tools.read"));

        mockMvc.perform(post("/oauth2/token")
                        .with(httpBasic(agent.clientId(), agent.clientSecret()))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "client_credentials")
                        .param("scope", "tools.invoke"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void protectedToolAcceptsValidTokenWithRequiredScope() throws Exception {
        AgentCreatedResponse agent = registerAgent("tool-agent", List.of("tools.read"));
        String token = requestToken(agent.clientId(), agent.clientSecret(), "tools.read");

        mockMvc.perform(get("/api/tools/demo").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.agent_id").value(agent.id().toString()));
    }

    @Test
    void protectedToolRejectsMissingToken() throws Exception {
        mockMvc.perform(get("/api/tools/demo")).andExpect(status().isUnauthorized());
    }

    @Test
    void protectedToolRejectsInvalidToken() throws Exception {
        mockMvc.perform(get("/api/tools/demo").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedToolRejectsTokenWithoutRequiredScope() throws Exception {
        AgentCreatedResponse agent = registerAgent("invoke-only-agent", List.of("tools.invoke"));
        String token = requestToken(agent.clientId(), agent.clientSecret(), "tools.invoke");

        mockMvc.perform(get("/api/tools/demo").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void approverCanApprovePendingRequest() throws Exception {
        AgentCreatedResponse agent = registerAgent("approval-agent", List.of("tools.read"));
        JsonNode created = createApproval(agent.id());

        mockMvc.perform(post("/api/approvals/{id}/decision", created.get("id").asText())
                        .with(user("approver").roles("APPROVER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decision":"APPROVED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.decidedBy").value("approver"))
                .andExpect(jsonPath("$.decidedAt").isNotEmpty());
    }

    @Test
    void approverCanRejectPendingRequest() throws Exception {
        AgentCreatedResponse agent = registerAgent("reject-agent", List.of("tools.read"));
        JsonNode created = createApproval(agent.id());

        mockMvc.perform(post("/api/approvals/{id}/decision", created.get("id").asText())
                        .with(user("approver").roles("APPROVER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decision":"REJECTED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.decidedBy").value("approver"));
    }

    @Test
    void authenticatedCallerCanReadApprovalStatus() throws Exception {
        AgentCreatedResponse agent = registerAgent("read-approval-agent", List.of("tools.read"));
        JsonNode created = createApproval(agent.id());

        mockMvc.perform(get("/api/approvals/{id}", created.get("id").asText())
                        .with(user("approver").roles("APPROVER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(created.get("id").asText()))
                .andExpect(jsonPath("$.agentId").value(agent.id().toString()))
                .andExpect(jsonPath("$.action").value("calendar.event.delete"))
                .andExpect(jsonPath("$.resourceId").value("event-123"))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void unauthenticatedCallerCannotCreateApproval() throws Exception {
        mockMvc.perform(post("/api/approvals")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "agentId", UUID.randomUUID(),
                                "action", "calendar.event.delete",
                                "resourceId", "event-123"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void approvalForUnknownAgentIsNotFound() throws Exception {
        mockMvc.perform(post("/api/approvals")
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "agentId", UUID.randomUUID(),
                                "action", "calendar.event.delete",
                                "resourceId", "event-123"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void pendingIsNotAValidDecision() throws Exception {
        AgentCreatedResponse agent = registerAgent("invalid-decision-agent", List.of("tools.read"));
        JsonNode created = createApproval(agent.id());

        mockMvc.perform(post("/api/approvals/{id}/decision", created.get("id").asText())
                        .with(user("approver").roles("APPROVER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decision":"PENDING"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void decidedRequestCannotBeDecidedAgain() throws Exception {
        AgentCreatedResponse agent = registerAgent("double-decision-agent", List.of("tools.read"));
        JsonNode created = createApproval(agent.id());
        String approvalId = created.get("id").asText();

        mockMvc.perform(post("/api/approvals/{id}/decision", approvalId)
                        .with(user("approver").roles("APPROVER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decision":"REJECTED"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/approvals/{id}/decision", approvalId)
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decision":"APPROVED"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void approvalResponseIncludesAgentName() throws Exception {
        AgentCreatedResponse agent = registerAgent("named-approval-agent", List.of("tools.read"));
        JsonNode created = createApproval(agent.id());

        mockMvc.perform(get("/api/approvals/{id}", created.get("id").asText())
                        .with(user("approver").roles("APPROVER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.agentName").value("named-approval-agent"));
    }

    @Test
    void approverCanListApprovalsFilteredByStatus() throws Exception {
        AgentCreatedResponse agent = registerAgent("list-approval-agent", List.of("tools.read"));
        JsonNode created = createApproval(agent.id());
        String approvalId = created.get("id").asText();

        mockMvc.perform(post("/api/approvals/{id}/decision", approvalId)
                        .with(user("approver").roles("APPROVER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decision":"APPROVED"}
                                """))
                .andExpect(status().isOk());

        MvcResult result = mockMvc.perform(get("/api/approvals")
                        .param("status", "APPROVED")
                        .with(user("approver").roles("APPROVER")))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode approvals = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(approvals.isArray()).isTrue();
        boolean found = false;
        for (JsonNode node : approvals) {
            assertThat(node.get("status").asText()).isEqualTo("APPROVED");
            if (node.get("id").asText().equals(approvalId)) {
                found = true;
            }
        }
        assertThat(found).isTrue();
    }

    @Test
    void anonymousCannotListApprovals() throws Exception {
        mockMvc.perform(get("/api/approvals")).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownApprovalStatusFilterIsRejected() throws Exception {
        mockMvc.perform(get("/api/approvals")
                        .param("status", "NOT_A_STATUS")
                        .with(user("approver").roles("APPROVER")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminCanRevokeAgentAndRevokedAgentCannotRequestTokens() throws Exception {
        AgentCreatedResponse agent = registerAgent("revoked-agent", List.of("tools.read"));

        mockMvc.perform(post("/api/admin/agents/{id}/revoke", agent.id())
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        MvcResult listResult = mockMvc.perform(get("/api/admin/agents").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode agents = objectMapper.readTree(listResult.getResponse().getContentAsString());
        JsonNode revoked = null;
        for (JsonNode node : agents) {
            if (node.get("id").asText().equals(agent.id().toString())) {
                revoked = node;
                break;
            }
        }
        assertThat(revoked).isNotNull();
        assertThat(revoked.get("revoked").asBoolean()).isTrue();

        mockMvc.perform(post("/oauth2/token")
                        .with(httpBasic(agent.clientId(), agent.clientSecret()))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "client_credentials")
                        .param("scope", "tools.read"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nonAdminCannotRevokeAgent() throws Exception {
        AgentCreatedResponse agent = registerAgent("guarded-agent", List.of("tools.read"));

        mockMvc.perform(post("/api/admin/agents/{id}/revoke", agent.id())
                        .with(user("approver").roles("APPROVER"))
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    private JsonNode createApproval(UUID agentId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/approvals")
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "agentId", agentId,
                                "action", "calendar.event.delete",
                                "resourceId", "event-123",
                                "description", "Delete an existing calendar event"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private AgentCreatedResponse registerAgent(String name, List<String> scopes) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/agents")
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateAgentRequest(name, "demo", scopes))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), AgentCreatedResponse.class);
    }

    private String requestToken(String clientId, String clientSecret, String scope) throws Exception {
        MvcResult result = mockMvc.perform(post("/oauth2/token")
                        .with(httpBasic(clientId, clientSecret))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "client_credentials")
                        .param("scope", scope))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access_token").isNotEmpty())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("access_token").asText();
    }
}
