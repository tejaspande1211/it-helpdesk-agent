package com.tejas.ithelpdeskagent.service;

import com.tejas.ithelpdeskagent.dto.auth.AuthResponse;
import com.tejas.ithelpdeskagent.dto.auth.LoginRequest;
import com.tejas.ithelpdeskagent.dto.auth.RegisterRequest;
import com.tejas.ithelpdeskagent.entity.User;
import com.tejas.ithelpdeskagent.enums.Role;
import com.tejas.ithelpdeskagent.exception.EmailAlreadyRegisteredException;
import com.tejas.ithelpdeskagent.repository.UserRepository;
import com.tejas.ithelpdeskagent.security.AppUserDetails;
import com.tejas.ithelpdeskagent.security.JwtService;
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

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {

        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new EmailAlreadyRegisteredException(
                    "An account with this email already exists"
            );
        }

        String encodedPassword =
                passwordEncoder.encode(request.password());

        User user = new User(
                request.name().trim(),
                email,
                encodedPassword,
                Role.USER
        );

        User savedUser = userRepository.save(user);

        String token = jwtService.generateToken(savedUser);

        return new AuthResponse(
                token,
                "Bearer",
                jwtService.getExpiration() / 1000
        );
    }

    public AuthResponse login(LoginRequest request) {

        String email = request.email().trim().toLowerCase();

        Authentication authentication =
                authenticationManager.authenticate(
                        new UsernamePasswordAuthenticationToken(
                                email,
                                request.password()
                        )
                );

        AppUserDetails userDetails =
                (AppUserDetails) authentication.getPrincipal();

        String token = jwtService.generateToken(userDetails.getUser());

        return new AuthResponse(
                token,
                "Bearer",
                jwtService.getExpiration() / 1000
        );
    }
}