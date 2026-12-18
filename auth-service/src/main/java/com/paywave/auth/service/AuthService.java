package com.paywave.auth.service;

import com.paywave.auth.dto.AuthResponse;
import com.paywave.auth.dto.LoginRequest;
import com.paywave.auth.dto.RegisterRequest;
import com.paywave.auth.dto.UserResponse;
import com.paywave.auth.entity.AppUser;
import com.paywave.auth.exception.ConflictException;
import com.paywave.auth.exception.NotFoundException;
import com.paywave.auth.messaging.OutboundEvent;
import com.paywave.auth.repository.AppUserRepository;
import com.paywave.common.events.Topics;
import com.paywave.common.events.UserRegisteredEvent;
import com.paywave.common.security.JwtUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtils jwtUtils;
    private final ApplicationEventPublisher events;

    public AuthService(AppUserRepository users, PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager, JwtUtils jwtUtils,
                       ApplicationEventPublisher events) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtUtils = jwtUtils;
        this.events = events;
    }

    /**
     * Saves the user and raises UserRegisteredEvent. The event reaches Kafka only after the commit,
     * and then wallet-service and notification-service react on their own time.
     * Registration does not wait for them - that is the point of async messaging.
     */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (users.existsByUsername(request.username())) {
            throw new ConflictException("Username is already taken");
        }
        if (users.existsByEmail(request.email())) {
            throw new ConflictException("Email is already registered");
        }
        AppUser saved = users.save(new AppUser(request.username(), request.email(),
                passwordEncoder.encode(request.password()), request.fullName()));

        UserRegisteredEvent event = new UserRegisteredEvent(UUID.randomUUID().toString(), saved.getId(),
                saved.getUsername(), saved.getEmail(), saved.getFullName(), Instant.now());
        events.publishEvent(new OutboundEvent(Topics.USER_REGISTERED, String.valueOf(saved.getId()), event));

        return UserResponse.from(saved);
    }

    /** AuthenticationManager loads the user and compares the BCrypt hash; bad credentials throw. */
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password()));

        AppUser user = users.findByUsername(request.username())
                .orElseThrow(() -> new NotFoundException("User not found"));
        String token = jwtUtils.generateToken(user.getId(), user.getUsername(), user.getRole().name());
        return new AuthResponse(token, "Bearer", jwtUtils.validitySeconds(), UserResponse.from(user));
    }

    @Transactional(readOnly = true)
    public UserResponse getUser(Long userId) {
        return users.findById(userId)
                .map(UserResponse::from)
                .orElseThrow(() -> new NotFoundException("User not found"));
    }
}
