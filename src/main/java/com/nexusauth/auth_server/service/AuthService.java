package com.nexusauth.auth_server.service;

import com.nexusauth.auth_server.dto.RegisterRequest;
import com.nexusauth.auth_server.dto.UserResponse;
import com.nexusauth.auth_server.entity.User;
import com.nexusauth.auth_server.exception.EmailAlreadyExistsException;
import com.nexusauth.auth_server.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder){
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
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
}
