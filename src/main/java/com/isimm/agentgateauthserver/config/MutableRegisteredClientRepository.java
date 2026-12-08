package com.isimm.agentgateauthserver.config;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.util.Assert;

/**
 * Thread-safe in-memory client store that supports registering agents after startup.
 * SAS {@code InMemoryRegisteredClientRepository} is constructed from a fixed list.
 */
public final class MutableRegisteredClientRepository implements RegisteredClientRepository {

    private final ConcurrentMap<String, RegisteredClient> byId = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, RegisteredClient> byClientId = new ConcurrentHashMap<>();

    @Override
    public void save(RegisteredClient registeredClient) {
        Assert.notNull(registeredClient, "registeredClient cannot be null");
        byId.put(registeredClient.getId(), registeredClient);
        byClientId.put(registeredClient.getClientId(), registeredClient);
    }

    @Override
    public RegisteredClient findById(String id) {
        return id == null ? null : byId.get(id);
    }

    @Override
    public RegisteredClient findByClientId(String clientId) {
        return clientId == null ? null : byClientId.get(clientId);
    }

    /** Remove a client so it can no longer authenticate. */
    public void deleteByClientId(String clientId) {
        if (clientId == null) {
            return;
        }
        RegisteredClient removed = byClientId.remove(clientId);
        if (removed != null) {
            byId.remove(removed.getId());
        }
    }
}
