package com.nexusauth.auth_server.service;

import com.nexusauth.auth_server.dto.AuthResponse;
import com.nexusauth.auth_server.entity.User;
import com.nexusauth.auth_server.exception.InvalidRefreshTokenException;
import com.nexusauth.auth_server.security.JwtService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class TokenService {

    private final JwtService jwtService;
    private final RefreshTokenService refreshTokens;

    public TokenService(JwtService jwtService, RefreshTokenService refreshTokens) {
        this.jwtService = jwtService; this.refreshTokens = refreshTokens;
    }

    @Transactional
    public AuthResponse issueFor(User user, ClientMeta meta) {                 // fresh login → new family
        var refresh = refreshTokens.issue(user, UUID.randomUUID(), meta);
        return response(user, refresh.rawToken());
    }

    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public AuthResponse refresh(String rawRefreshToken, ClientMeta meta) {
        var rotation = refreshTokens.rotate(rawRefreshToken, meta);
        return response(rotation.user(), rotation.newRawToken());
    }

    public void logout(String rawRefreshToken) { refreshTokens.revokeFamilyOf(rawRefreshToken); }
    public void logoutAll(UUID userId)         { refreshTokens.revokeAllForUser(userId); }

    private AuthResponse response(User user, String rawRefresh) {
        return new AuthResponse(jwtService.generateAccessToken(user), rawRefresh, "Bearer", jwtService.getAccessTokenTtlSeconds());
    }
}
