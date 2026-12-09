package com.nexusauth.auth_server.config;

import com.nexusauth.auth_server.repository.UserRepository;
import com.nexusauth.auth_server.security.JwtProperties;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.oidc.endpoint.OidcParameterNames;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.authorization.JdbcOAuth2AuthorizationConsentService;
import org.springframework.security.oauth2.server.authorization.JdbcOAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationConsentService;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.client.JdbcRegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.config.annotation.web.configuration.OAuth2AuthorizationServerConfiguration;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;

import java.io.InputStream;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.ArrayList;
import java.util.List;

@Configuration
public class AuthorizationServerConfig {
    private static final Logger log = LoggerFactory.getLogger(AuthorizationServerConfig.class);

    /** The ONE signing key. Used by SAS (access/ID tokens) and by JwtService (first-party tokens). */
    @Bean
    JWKSource<SecurityContext> jwkSource(JwtProperties props, ResourceLoader loader, Environment env) throws Exception {
        RSAKey rsa;
        if (hasText(props.privateKeyLocation()) && hasText(props.publicKeyLocation())) {
            RSAPrivateKey priv = read(loader.getResource(props.privateKeyLocation()), true);
            RSAPublicKey pub = read(loader.getResource(props.publicKeyLocation()), false);
            rsa = new RSAKey.Builder(pub).privateKey(priv).keyIDFromThumbprint().build();
        } else {
            if (env.acceptsProfiles(Profiles.of("prod"))) {
                // Fail closed: an ephemeral key in prod silently invalidates every token on each restart.
                throw new IllegalStateException("app.jwt.private-key-location and app.jwt.public-key-location must be set in the prod profile");
            }
            log.warn("No RSA key configured: generating an EPHEMERAL key. All tokens die on restart. Never do this in prod.");
            KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
            gen.initialize(2048);
            KeyPair kp = gen.generateKeyPair();
            rsa = new RSAKey.Builder((RSAPublicKey) kp.getPublic()).privateKey(kp.getPrivate()).keyIDFromThumbprint().build();
        }
        return new ImmutableJWKSet<>(new JWKSet(rsa));
    }

    @SuppressWarnings("unchecked")
    private static <T> T read(Resource r, boolean isPrivate) throws Exception {
        try (InputStream in = r.getInputStream()) {
            return (T) (isPrivate ? RsaKeyConverters.pkcs8().convert(in) : RsaKeyConverters.x509().convert(in));
        }
    }
    private static boolean hasText(String s) { return s != null && !s.isBlank(); }

    @Bean
    JwtEncoder jwtEncoder(JWKSource<SecurityContext> jwkSource) { return new NimbusJwtEncoder(jwkSource); }

    /** Used by the SAS chain (/userinfo) and the /api chain. Verifies signature + exp + issuer. */
    @Bean
    JwtDecoder jwtDecoder(JWKSource<SecurityContext> jwkSource, JwtProperties props) {
        NimbusJwtDecoder decoder = (NimbusJwtDecoder) OAuth2AuthorizationServerConfiguration.jwtDecoder(jwkSource);
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(props.issuer()));
        return decoder;
    }

    @Bean
    AuthorizationServerSettings authorizationServerSettings(JwtProperties props) {
        return AuthorizationServerSettings.builder().issuer(props.issuer()).build();
    }

    @Bean
    RegisteredClientRepository registeredClientRepository(JdbcTemplate jdbc) { return new JdbcRegisteredClientRepository(jdbc); }

    @Bean
    OAuth2AuthorizationService authorizationService(JdbcTemplate jdbc, RegisteredClientRepository clients) {
        return new JdbcOAuth2AuthorizationService(jdbc, clients);
    }

    @Bean
    OAuth2AuthorizationConsentService consentService(JdbcTemplate jdbc, RegisteredClientRepository clients) {
        return new JdbcOAuth2AuthorizationConsentService(jdbc, clients);
    }

    /** Puts uid + roles into access tokens (resource servers can't query our DB) and email/profile into ID tokens. */
    @Bean
    OAuth2TokenCustomizer<JwtEncodingContext> tokenCustomizer(UserRepository users) {
        return ctx -> {
            if (AuthorizationGrantType.CLIENT_CREDENTIALS.equals(ctx.getAuthorizationGrantType())) return;
            boolean access = org.springframework.security.oauth2.server.authorization.OAuth2TokenType.ACCESS_TOKEN.equals(ctx.getTokenType());
            boolean idToken = OidcParameterNames.ID_TOKEN.equals(ctx.getTokenType().getValue());
            if (!access && !idToken) return;

            users.findByEmail(ctx.getPrincipal().getName()).ifPresent(u -> {
                List<String> roles = new ArrayList<>(u.getRoles().stream().map(r -> r.getName().name()).sorted().toList());
                ctx.getClaims().claim("uid", u.getId().toString()).claim("roles", roles);
                if (idToken) {
                    if (ctx.getAuthorizedScopes().contains("email"))
                        ctx.getClaims().claim("email", u.getEmail()).claim("email_verified", u.isEmailVerified());
                    if (ctx.getAuthorizedScopes().contains("profile") && u.getDisplayName() != null)
                        ctx.getClaims().claim("name", u.getDisplayName());
                }
            });
        };
    }
}