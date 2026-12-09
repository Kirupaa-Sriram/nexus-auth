package com.nexusauth.common.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Documents exactly how a JWT becomes Spring authorities, including the case that used to cause 403. */
public class NexusJwtAuthenticationConverterTest {
    private final NexusJwtAuthenticationConverter converter = new NexusJwtAuthenticationConverter();

    private static Jwt jwt(Map<String, Object> claims) {
        Jwt.Builder builder = Jwt.withTokenValue("t").header("alg", "RS256")
                .subject("alice@example.com")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60));
        claims.forEach(builder::claim);
        return builder.build();
    }

    private List<String> authorities(Jwt jwt) {
        return converter.convert(jwt).getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList();
    }

    @Test
    void spaceDelimitedScopeClaimBecomesScopeAuthorities() {
        assertThat(authorities(jwt(Map.of("scope", "notes.read notes.write"))))
                .containsExactly("SCOPE_notes.read", "SCOPE_notes.write");
    }

    @Test
    void scopeListClaimFromSpringAuthorizationServerBecomesScopeAuthorities() {
        assertThat(authorities(jwt(Map.of("scope", List.of("openid", "notes.read")))))
                .containsExactly("SCOPE_notes.read", "SCOPE_openid");
    }

    @Test
    void rolesClaimIsMappedAsIs() {
        assertThat(authorities(jwt(Map.of("roles", List.of("ROLE_USER", "ROLE_ADMIN")))))
                .containsExactly("ROLE_ADMIN", "ROLE_USER");
    }

    @Test
    void tokenWithRolesButNoScopeHasNoScopeAuthorities() {
        // This is the original bug: the login token had ROLE_USER but no scope claim,
        // so hasAuthority('SCOPE_notes.read') was always false -> 403.
        assertThat(authorities(jwt(Map.of("roles", List.of("ROLE_USER")))))
                .containsExactly("ROLE_USER")
                .noneMatch(a -> a.startsWith("SCOPE_"));
    }
}
