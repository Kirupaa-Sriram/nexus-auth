package com.nexusauth.auth_server.dto;

public record AuthResponse (String accessToken,  String refreshToken, String tokenType, long expiresIn){
}
