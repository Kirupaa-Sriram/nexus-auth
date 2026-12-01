package com.nexusauth.auth_server.controller;

import com.nexusauth.auth_server.dto.UserResponse;
import com.nexusauth.auth_server.security.CustomUserDetails;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal CustomUserDetails principal){
        return new UserResponse(principal.getId(), principal.getUsername());
    }
}
