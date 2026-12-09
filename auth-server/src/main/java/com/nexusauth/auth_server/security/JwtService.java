package com.nexusauth.auth_server.security;

import com.nexusauth.auth_server.entity.User;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/** Mints first-party access tokens. Verification is done by Spring's JwtDecoder, not by us. */
@Service
public class JwtService {

    private final JwtEncoder encoder;
    private final JwtProperties props;

    public JwtService(JwtEncoder encoder, JwtProperties props){
        this.encoder = encoder;
        this.props = props;
    }

    /** user.getRoles() must be initialised (EntityGraph or open transaction). */
    public String generateAccessToken(User user){
        Instant now = Instant.now();
        List<String> roles = user.getRoles().stream()
                .map(r -> r.getName().name())
                .sorted().toList();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(props.issuer())
                .subject(user.getEmail())
                .issuedAt(now)
                .expiresAt(now.plus(props.accessTokenTtl()))
                .id(UUID.randomUUID().toString())
                .claim("uid", user.getId().toString())
                .claim("email", user.getEmail())
                .claim("roles", roles)
                // RFC 9068 style: space-delimited string. Same shape Spring Authorization Server emits for OAuth2 tokens.
                .claim("scope", String.join(" ", props.firstPartyScopes()))
                .build();

        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();

    }

    public long getAccessTokenTtlSeconds() {
        return props.accessTokenTtl().toSeconds();
    }
}
