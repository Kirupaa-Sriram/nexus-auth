package com.nexusauth.auth_server.controller;

import com.nexusauth.auth_server.dto.UserResponse;
import com.nexusauth.auth_server.security.CustomUserDetails;
import com.nexusauth.auth_server.service.UserService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Users") @SecurityRequirement(name = "bearerAuth")
public class UserController {

    private final UserService users;
    public UserController(UserService users) { this.users = users; }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return users.get(UUID.fromString(jwt.getClaimAsString("uid")));
    }

    // Pattern: role OR ownership. `authentication` is a JwtAuthenticationToken → .token.claims
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or #id.toString() == authentication.token.claims['uid']")
    public UserResponse byId(@PathVariable UUID id) { return users.get(id); }
}
