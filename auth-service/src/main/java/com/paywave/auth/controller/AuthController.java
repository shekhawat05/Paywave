package com.paywave.auth.controller;

import com.paywave.auth.dto.AuthResponse;
import com.paywave.auth.dto.LoginRequest;
import com.paywave.auth.dto.RegisterRequest;
import com.paywave.auth.dto.UserResponse;
import com.paywave.auth.service.AuthService;
import com.paywave.common.web.GatewayHeaders;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    /** Protected by the gateway: the X-User-Id header is only there after a valid JWT. */
    @GetMapping("/me")
    public UserResponse me(@RequestHeader(GatewayHeaders.USER_ID) Long userId) {
        return authService.getUser(userId);
    }
}
