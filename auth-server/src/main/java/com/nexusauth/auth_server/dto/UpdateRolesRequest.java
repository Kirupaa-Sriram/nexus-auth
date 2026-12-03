package com.nexusauth.auth_server.dto;

import com.nexusauth.auth_server.entity.RoleName;
import jakarta.validation.constraints.NotEmpty;

import java.util.Set;

public record UpdateRolesRequest(@NotEmpty Set<RoleName> roles) {}
