
package com.banking.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.banking.dto.RegisterRequest;
import com.banking.dto.LoginRequest;
import com.banking.dto.LoginResponse;
import com.banking.service.AuthService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    // Welcome API
    @GetMapping("/welcome")
    public ResponseEntity<String> welcome() {
        return ResponseEntity.ok(
            "Welcome to Online Banking Authentication!"
        );
    }

    // Customer Registration API
    @PostMapping("/register")
    public ResponseEntity<String> register(
            @Valid @RequestBody RegisterRequest request) {

        String message = authService.register(request);

        return ResponseEntity.ok(message);
    }

    // Customer Login API
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request) {

        LoginResponse response = authService.login(request);

        return ResponseEntity.ok(response);
    }

    // Logout API
    @PostMapping("/logout")
    public ResponseEntity<String> logout() {
        return ResponseEntity.ok(
            "Logout successful. Please discard your JWT token."
        );
    }
}
