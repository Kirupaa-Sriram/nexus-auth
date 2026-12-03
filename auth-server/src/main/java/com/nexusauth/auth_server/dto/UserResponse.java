package com.nexusauth.auth_server.dto;

import com.nexusauth.auth_server.entity.User;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public record UserResponse (UUID id, String email, String displayName, Set<String> roles, boolean enabled) {
    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getEmail(), u.getDisplayName(),
                u.getRoles().stream().map(r -> r.getName().name()).collect(Collectors.toSet()), u.isEnabled());
    }
}
