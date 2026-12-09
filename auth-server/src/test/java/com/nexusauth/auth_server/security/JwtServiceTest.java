package com.nexusauth.auth_server.security;

import com.nexusauth.auth_server.entity.Role;
import com.nexusauth.auth_server.entity.RoleName;
import com.nexusauth.auth_server.entity.User;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Pure unit test: no Spring context, no database. Guards the regression that caused 403 on /api/notes. */
public class JwtServiceTest {
    private static JwtProperties props(List<String> scopes) {
        return new JwtProperties("http://issuer.test", Duration.ofMinutes(15), Duration.ofDays(7), null, null, scopes);
    }

    private static JwtClaimsSet mintFor(JwtProperties props) {
        JwtEncoder encoder = mock(JwtEncoder.class);
        when(encoder.encode(any())).thenReturn(
                Jwt.withTokenValue("signed").header("alg", "RS256").claim("k", "v").build());

        User user = new User("alice@example.com", "{bcrypt}hash");
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        user.addRole(new Role(RoleName.ROLE_USER));

        new JwtService(encoder, props).generateAccessToken(user);

        ArgumentCaptor<JwtEncoderParameters> captor = ArgumentCaptor.forClass(JwtEncoderParameters.class);
        verify(encoder).encode(captor.capture());
        return captor.getValue().getClaims();
    }

    @Test
    void accessTokenCarriesConfiguredScopesAsSpaceDelimitedString() {
        JwtClaimsSet claims = mintFor(props(List.of("notes.read", "notes.write")));

        assertThat(claims.getClaimAsString("scope")).isEqualTo("notes.read notes.write");
    }

    @Test
    void accessTokenStillCarriesRolesAndIdentity() {
        JwtClaimsSet claims = mintFor(props(List.of("notes.read")));

        assertThat(claims.getClaimAsStringList("roles")).containsExactly("ROLE_USER");
        assertThat(claims.getClaimAsString("email")).isEqualTo("alice@example.com");
        assertThat(claims.getClaimAsString("uid")).isNotBlank();
    }

    @Test
    void missingScopeConfigurationFallsBackToNotesScopes() {
        JwtClaimsSet claims = mintFor(props(null));

        assertThat(claims.getClaimAsString("scope")).isEqualTo("notes.read notes.write");
    }
}
