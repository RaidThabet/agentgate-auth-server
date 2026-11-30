package com.isimm.agentgateauthserver.agent;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.stereotype.Repository;

@Repository
public class AgentRepository {

    private final ConcurrentMap<UUID, Agent> byId = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, Agent> byRegisteredClientId = new ConcurrentHashMap<>();

    public void save(Agent agent) {
        byId.put(agent.id(), agent);
        byRegisteredClientId.put(agent.registeredClientId(), agent);
    }

    public Optional<Agent> findById(UUID id) {
        return Optional.ofNullable(byId.get(id));
    }

    public Optional<Agent> findByRegisteredClientId(String registeredClientId) {
        return Optional.ofNullable(byRegisteredClientId.get(registeredClientId));
    }

    public Collection<Agent> findAll() {
        return byId.values();
    }
}
