package com.nexusauth.auth_server.service;

import com.nexusauth.auth_server.audit.AuditService;
import com.nexusauth.auth_server.entity.RefreshToken;
import com.nexusauth.auth_server.entity.User;
import com.nexusauth.auth_server.exception.InvalidRefreshTokenException;
import com.nexusauth.auth_server.repository.RefreshTokenRepository;
import com.nexusauth.auth_server.security.JwtProperties;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class RefreshTokenService {
    private static final SecureRandom RANDOM = new SecureRandom();

    public record Issued(String rawToken, RefreshToken entity) {}
    public record Rotation(User user, String newRawToken) {}

    private final RefreshTokenRepository repo;
    private final JwtProperties props;
    private final AuditService audit;
    private final MeterRegistry metrics;


    public RefreshTokenService(RefreshTokenRepository repo, JwtProperties props, AuditService audit, MeterRegistry metrics) {
        this.repo = repo; this.props = props; this.audit = audit; this.metrics = metrics;
    }

    /** New login → new family. Rotation → same family. */
    @Transactional
    public Issued issue(User user, UUID familyId, ClientMeta meta) {
        byte[] bytes = new byte[32];                                   // 256 bits of entropy
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        RefreshToken entity = repo.save(new RefreshToken(
                sha256(raw), user, familyId, Instant.now().plus(props.refreshTokenTtl()),
                meta.userAgent(), meta.ip()));
        return new Issued(raw, entity);
    }

    /**
     * noRollbackFor is essential: on reuse we revoke the whole family and THEN throw.
     * Without it the revocation would be rolled back together with the exception.
     */
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public Rotation rotate(String rawToken, ClientMeta meta) {
        RefreshToken current = repo.findByTokenHash(sha256(rawToken))
                .orElseThrow(() -> new InvalidRefreshTokenException("unknown token"));
        Instant now = Instant.now();
        User user = current.getUser();
        String email = user.getEmail();                                // read before bulk update clears the context
        UUID family = current.getFamilyId();

        if (current.isRevoked()) {                                     // an old token was replayed → assume theft
            repo.revokeFamily(family, now);
            audit.record("REFRESH_TOKEN_REUSE_DETECTED", email, "family=" + family);
            metrics.counter("nexus.auth.refresh.reuse.detected").increment();
            throw new InvalidRefreshTokenException("reuse detected");
        }
        if (current.isExpired(now) || !user.isEnabled()) {
            repo.revokeFamily(family, now);
            throw new InvalidRefreshTokenException("expired or user disabled");
        }

        Issued next = issue(user, family, meta);
        current.revoke(now, next.entity().getId());
        audit.record("TOKEN_REFRESHED", email, "family=" + family);
        metrics.counter("nexus.auth.refresh.rotated").increment();
        return new Rotation(user, next.rawToken());
    }

    @Transactional
    public void revokeFamilyOf(String rawToken) {                      // logout: idempotent, never reveals validity
        repo.findByTokenHash(sha256(rawToken)).ifPresent(t -> {
            repo.revokeFamily(t.getFamilyId(), Instant.now());
            audit.record("LOGOUT", t.getUser().getEmail(), "family=" + t.getFamilyId());
        });
    }

    @Transactional
    public void revokeAllForUser(UUID userId) { repo.revokeAllForUser(userId, Instant.now()); }

    @Transactional
    public int purgeExpired() { return repo.deleteExpiredBefore(Instant.now().minusSeconds(86_400)); }

    private static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}