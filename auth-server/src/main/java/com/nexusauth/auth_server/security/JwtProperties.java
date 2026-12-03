package com.nexusauth.auth_server.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        String issuer,
        Duration accessTokenTtl,
        Duration refreshTokenTtl,
        String privateKeyLocation,   // e.g. file:/run/secrets/jwt_private.pem (PKCS#8). Blank → ephemeral dev key
        String publicKeyLocation){}
