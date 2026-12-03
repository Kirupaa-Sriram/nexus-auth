package com.nexusauth.auth_server.service;

import com.nexusauth.auth_server.audit.AuditService;
import com.nexusauth.auth_server.dto.AuthResponse;
import com.nexusauth.auth_server.dto.LoginRequest;
import com.nexusauth.auth_server.dto.RegisterRequest;
import com.nexusauth.auth_server.dto.UserResponse;
import com.nexusauth.auth_server.entity.RoleName;
import com.nexusauth.auth_server.entity.User;
import com.nexusauth.auth_server.exception.EmailAlreadyExistsException;
import com.nexusauth.auth_server.repository.RoleRepository;
import com.nexusauth.auth_server.repository.UserRepository;
import com.nexusauth.auth_server.security.CustomUserDetails;
import com.nexusauth.auth_server.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;
    private final AuthenticationManager authManager;
    private final TokenService tokens;
    private final AuditService audit;

    public AuthService(UserRepository users, RoleRepository roles, PasswordEncoder encoder,
                       AuthenticationManager authManager, TokenService tokens, AuditService audit) {
        this.users = users; this.roles = roles; this.encoder = encoder;
        this.authManager = authManager; this.tokens = tokens; this.audit = audit;
    }

    @Transactional
    public UserResponse register(RegisterRequest req) {
        String email = req.email().toLowerCase().trim();
        if (users.existsByEmail(email)) throw new EmailAlreadyExistsException(email);

        User user = new User(email, encoder.encode(req.password()));
        user.addRole(roles.findByName(RoleName.ROLE_USER).orElseThrow());
        users.save(user);
        audit.record("USER_REGISTERED", email, null);
        return UserResponse.from(user);
    }

    public AuthResponse login(LoginRequest req, ClientMeta meta) {
        Authentication auth = authManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(req.email().toLowerCase().trim(), req.password()));
        User user = users.findByEmail(auth.getName()).orElseThrow();
        return tokens.issueFor(user, meta);
    }
}
