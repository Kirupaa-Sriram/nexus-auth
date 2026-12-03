package com.nexusauth.auth_server.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "nexus.clients")
public record ClientProperties(String notesSecret,
                               String notesRedirectUri,
                               List<String> spaRedirectUris) {}
