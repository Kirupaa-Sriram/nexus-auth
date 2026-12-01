package com.nexusauth.auth_server.dto;

import java.util.UUID;

public record UserResponse (
  UUID id, String email
){}
