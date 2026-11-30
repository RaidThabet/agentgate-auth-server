package com.isimm.agentgateauthserver.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "agentgate.demo")
public record DemoUserProperties(String adminPassword, String approverPassword) {
}
