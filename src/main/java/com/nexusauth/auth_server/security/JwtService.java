package com.nexusauth.auth_server.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {

    private final JwtProperties props;
    private final SecretKey key;

    public JwtService(JwtProperties props){
        this.props = props;
        // Fails fast at startup if the secret is shorter than 256 bits
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(props.secret()));
    }

    public String generateAccessToken(CustomUserDetails user){
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(props.issuer())
                .subject(user.getUsername())                // "sub": who this token is about
                .claim("uid",user.getId().toString()) // custom claim
                .id(UUID.randomUUID().toString())           // "jti": unique token id (used in Phase 4)
                .issuedAt(Date.from(now))
                .expiration((Date.from(now.plus(props.accessTokenTtl()))))
                .signWith(key)                               // HS256, chosen from the key size
                .compact();

    }

    /**
     * Verifies signature, expiry and issuer. Returns claims or throws JwtException
     * (ExpiredJwtException, SignatureException, MalformedJwtException are all subtypes).
     */

    public Claims parse(String token) throws JwtException {
        return Jwts.parser()
                .verifyWith(key)
                .requireIssuer(props.issuer())
                .clockSkewSeconds(30)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public long getAccessTokenTtlSeconds() {
        return props.accessTokenTtl().toSeconds();
    }
}
