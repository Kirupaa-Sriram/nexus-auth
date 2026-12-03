package com.nexusauth.auth_server.service;

import com.nexusauth.auth_server.audit.AuditService;
import com.nexusauth.auth_server.dto.UserResponse;
import com.nexusauth.auth_server.entity.Role;
import com.nexusauth.auth_server.entity.RoleName;
import com.nexusauth.auth_server.entity.User;
import com.nexusauth.auth_server.repository.RoleRepository;
import com.nexusauth.auth_server.repository.UserRepository;
import com.nexusauth.common.web.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class UserService {
    private final UserRepository users;
    private final RoleRepository roles;
    private final RefreshTokenService refreshTokens;
    private final AuditService audit;

    public UserService(UserRepository users, RoleRepository roles, RefreshTokenService refreshTokens, AuditService audit) {
        this.users = users; this.roles = roles; this.refreshTokens = refreshTokens; this.audit = audit;
    }

    @Transactional(readOnly = true)
    public UserResponse get(UUID id) { return UserResponse.from(find(id)); }

    @Transactional(readOnly = true)
    public Page<UserResponse> list(Pageable pageable) { return users.findAll(pageable).map(UserResponse::from); }

    @Transactional
    public UserResponse setRoles(UUID id, Set<RoleName> names, String actor) {
        User user = find(id);
        Set<Role> resolved = names.stream()
                .map(n -> roles.findByName(n).orElseThrow()).collect(Collectors.toSet());
        user.replaceRoles(resolved);
        audit.record("ROLES_CHANGED", actor, "target=" + user.getEmail() + " roles=" + names);
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse setEnabled(UUID id, boolean enabled, String actor) {
        User user = find(id);
        user.setEnabled(enabled);
        if (!enabled) refreshTokens.revokeAllForUser(id);      // access tokens still live ≤ TTL; refresh is cut now
        audit.record(enabled ? "USER_ENABLED" : "USER_DISABLED", actor, "target=" + user.getEmail());
        return UserResponse.from(user);
    }

    private User find(UUID id) {
        return users.findWithRolesById(id).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
