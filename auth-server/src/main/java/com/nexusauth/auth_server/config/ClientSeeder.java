package com.nexusauth.auth_server.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

/** Idempotent: creates missing clients only. To change a client in prod, ship a migration or admin tooling. */
@Component
public class ClientSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(ClientSeeder.class);

    private final RegisteredClientRepository repo;
    private final PasswordEncoder encoder;
    private final ClientProperties props;
    private final JdbcTemplate jdbc;


    public ClientSeeder(RegisteredClientRepository repo, PasswordEncoder encoder, ClientProperties props, JdbcTemplate jdbc) {
        this.repo = repo; this.encoder = encoder; this.props = props; this.jdbc = jdbc;
    }

    private static final TokenSettings TOKENS = TokenSettings.builder()
            .accessTokenTimeToLive(Duration.ofMinutes(15))
            .refreshTokenTimeToLive(Duration.ofDays(7))
            .reuseRefreshTokens(false)                         // refresh-token ROTATION in SAS too
            .idTokenSignatureAlgorithm(SignatureAlgorithm.RS256)
            .build();

    @Override
    public void run(ApplicationArguments args) {
        // First-party apps: confidential, no consent screen, only their own API scopes.
        reconcile(RegisteredClient.withId(UUID.randomUUID().toString())
                .clientId("notes-web").clientName("Notes App")
                .clientSecret(encoder.encode(props.notesSecret()))
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
                .redirectUri(props.notesRedirectUri())
                .scope(OidcScopes.OPENID).scope(OidcScopes.PROFILE).scope(OidcScopes.EMAIL)
                .scope("notes.read").scope("notes.write")
                .clientSettings(ClientSettings.builder().requireAuthorizationConsent(false).build())
                .tokenSettings(TOKENS).build(), props.notesSecret());

        // Public SPA / Postman: PKCE mandatory, consent screen shown, one token works against BOTH APIs.
        reconcile(RegisteredClient.withId(UUID.randomUUID().toString())
                .clientId("nexus-spa").clientName("Nexus SPA (third-party style)")
                .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
                .redirectUris(uris -> uris.addAll(props.spaRedirectUris()))
                .scope(OidcScopes.OPENID).scope(OidcScopes.PROFILE).scope(OidcScopes.EMAIL)
                .scope("notes.read").scope("notes.write")
                .clientSettings(ClientSettings.builder().requireProofKey(true).requireAuthorizationConsent(true).build())
                .tokenSettings(TOKENS).build(), null);
    }

    /** @param plainSecret the configured secret for confidential clients, null for public clients */
    private void reconcile(RegisteredClient desired, String plainSecret) {
        RegisteredClient existing = repo.findByClientId(desired.getClientId());
        if (existing == null) {
            repo.save(desired);
            log.info("Registered OAuth2 client {}", desired.getClientId());
            return;
        }
        // Update scopes, redirect URIs, grant types and settings in place. Keep the stored id, issue time and secret hash.
        repo.save(RegisteredClient.from(desired)
                .id(existing.getId())
                .clientIdIssuedAt(existing.getClientIdIssuedAt())
                .clientSecret(existing.getClientSecret())
                .build());

        // The JDBC repository's update statement does not touch the secret, so rotate it explicitly when it changed.
        if (plainSecret != null && !encoder.matches(plainSecret, existing.getClientSecret())) {
            jdbc.update("UPDATE oauth2_registered_client SET client_secret = ? WHERE id = ?",
                    encoder.encode(plainSecret), existing.getId());
            log.warn("Client secret for {} did not match configuration and was rotated", desired.getClientId());
        }
        log.info("Reconciled OAuth2 client {}", desired.getClientId());
    }

}
