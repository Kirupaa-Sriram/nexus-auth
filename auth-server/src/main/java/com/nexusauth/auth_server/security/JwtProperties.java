package com.nexusauth.auth_server.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        String issuer,
        Duration accessTokenTtl,
        Duration refreshTokenTtl,
        String privateKeyLocation,   // e.g. file:/run/secrets/jwt_private.pem (PKCS#8). Blank → ephemeral dev key (rejected in prod)
        String publicKeyLocation,
        List<String> firstPartyScopes){

    /** Scopes stamped on tokens minted by /api/auth/login and /api/auth/refresh when none are configured. */
    private static final List<String> DEFAULT_FIRST_PARTY_SCOPES = List.of("notes.read", "notes.write");

    public JwtProperties {
        firstPartyScopes = (firstPartyScopes == null || firstPartyScopes.isEmpty())
                ? DEFAULT_FIRST_PARTY_SCOPES
                : List.copyOf(firstPartyScopes);
    }
}
