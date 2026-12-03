package com.nexusauth.auth_server.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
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
    private final RegisteredClientRepository repo;
    private final PasswordEncoder encoder;
    private final ClientProperties props;

    public ClientSeeder(RegisteredClientRepository repo, PasswordEncoder encoder, ClientProperties props) {
        this.repo = repo; this.encoder = encoder; this.props = props;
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
        saveIfMissing(RegisteredClient.withId(UUID.randomUUID().toString())
                .clientId("notes-web").clientName("Notes App")
                .clientSecret(encoder.encode(props.notesSecret()))
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
                .redirectUri(props.notesRedirectUri())
                .scope(OidcScopes.OPENID).scope(OidcScopes.PROFILE).scope(OidcScopes.EMAIL)
                .scope("notes.read").scope("notes.write")
                .clientSettings(ClientSettings.builder().requireAuthorizationConsent(false).build())
                .tokenSettings(TOKENS).build());

        // Public SPA / Postman: PKCE mandatory, consent screen shown, one token works against BOTH APIs.
        saveIfMissing(RegisteredClient.withId(UUID.randomUUID().toString())
                .clientId("nexus-spa").clientName("Nexus SPA (third-party style)")
                .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
                .redirectUris(uris -> uris.addAll(props.spaRedirectUris()))
                .scope(OidcScopes.OPENID).scope(OidcScopes.PROFILE).scope(OidcScopes.EMAIL)
                .scope("notes.read").scope("notes.write").scope("tasks.read").scope("tasks.write")
                .clientSettings(ClientSettings.builder().requireProofKey(true).requireAuthorizationConsent(true).build())
                .tokenSettings(TOKENS).build());
    }

    private void saveIfMissing(RegisteredClient client) {
        if (repo.findByClientId(client.getClientId()) == null) repo.save(client);
    }
}
