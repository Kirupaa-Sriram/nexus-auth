package com.nexusauth.auth_server.service;

import com.nexusauth.auth_server.dto.AuthResponse;
import com.nexusauth.auth_server.dto.LoginRequest;
import com.nexusauth.auth_server.dto.RegisterRequest;
import com.nexusauth.auth_server.dto.UserResponse;
import com.nexusauth.auth_server.entity.User;
import com.nexusauth.auth_server.exception.EmailAlreadyExistsException;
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

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtService jwtService){
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public UserResponse register(RegisterRequest request){
        String email = request.email().toLowerCase().trim();

        if(userRepository.existsByEmail(email)){
            throw new EmailAlreadyExistsException(email);
        }

        User saved = userRepository.save(
                new User(email, passwordEncoder.encode(request.password()))
        );

        return new UserResponse(saved.getId(), saved.getEmail());
    }

    public AuthResponse login(LoginRequest request) {
        // Throws BadCredentialsException etc. on failure → GlobalExceptionHandler → 401
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(
                        request.email().toLowerCase().trim(), request.password()));

        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();

        return new AuthResponse(
                jwtService.generateAccessToken(user),
                "Bearer",
                jwtService.getAccessTokenTtlSeconds());
    }
}
