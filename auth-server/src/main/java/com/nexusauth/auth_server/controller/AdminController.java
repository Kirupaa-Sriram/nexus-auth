package com.nexusauth.auth_server.controller;

import com.nexusauth.auth_server.dto.SetEnabledRequest;
import com.nexusauth.auth_server.dto.UpdateRolesRequest;
import com.nexusauth.auth_server.dto.UserResponse;
import com.nexusauth.auth_server.service.UserService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")            // class-level: applies to every method; checked by the method-security proxy
@Tag(name = "Admin") @SecurityRequirement(name = "bearerAuth")
public class AdminController {
    private final UserService users;
    public AdminController(UserService users) { this.users = users; }

    @GetMapping
    public Page<UserResponse> list(Pageable pageable) { return users.list(pageable); }

    @PutMapping("/{id}/roles")
    public UserResponse setRoles(@PathVariable UUID id, @Valid @RequestBody UpdateRolesRequest req, Authentication auth) {
        return users.setRoles(id, req.roles(), auth.getName());
    }

    @PatchMapping("/{id}/enabled")
    public UserResponse setEnabled(@PathVariable UUID id, @RequestBody SetEnabledRequest req, Authentication auth) {
        return users.setEnabled(id, req.enabled(), auth.getName());
    }
}
