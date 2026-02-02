package com.webtrak.auth_service.controller;

import com.webtrak.auth_service.dto.request.LoginRequest;
import com.webtrak.auth_service.dto.request.SignupRequest;
import com.webtrak.auth_service.dto.response.LoginResponse;
import com.webtrak.auth_service.dto.response.SignupResponse;
import com.webtrak.auth_service.service.AuthService;
import com.webtrak.auth_service.service.TokenBlacklistService;
import com.webtrak.auth_service.util.JwtUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Authentication Controller
 * Handles login, logout, and user signup
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Authentication", description = "APIs for authentication operations")
public class AuthController {

    private final AuthService authService;
    private final TokenBlacklistService tokenBlacklistService;
    private final JwtUtil jwtUtil;

    /**
     * Signup/Register endpoint
     * Creates a new user account
     * Requires ADMIN role
     */
    @PostMapping("/signup")
    @Operation(summary = "Signup", description = "Register a new user account. Requires ADMIN role. Returns success message.")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<SignupResponse> signup(
            @Valid @RequestBody SignupRequest request,
            @RequestHeader("Authorization") String authHeader) {
        log.info("Signup attempt for email: {}", request.getEmail());
        SignupResponse response = authService.signup(request, authHeader);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Login endpoint
     * Authenticates user and returns JWT token
     */
    @PostMapping("/login")
    @Operation(summary = "Login", description = "Authenticate user with email and password. Returns JWT token.")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        log.info("Login attempt for email: {}", request.getEmail());
        LoginResponse response = authService.login(request.getEmail(), request.getPassword());
        return ResponseEntity.ok(response);
    }

    /**
     * Logout endpoint
     * Blacklists the JWT token to invalidate it immediately
     * Client should also discard the token
     */
    @PostMapping("/logout")
    @Operation(summary = "Logout", description = "Logout user and invalidate JWT token. Token will be blacklisted and cannot be used again.")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<Map<String, String>> logout(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            try {
                // Get token expiration time
                Long expirationTime = jwtUtil.getExpirationTimestampFromToken(token);
                
                // Add token to blacklist
                tokenBlacklistService.blacklistToken(token, expirationTime);
                
                log.info("User logged out - token blacklisted");
                
                Map<String, String> response = new HashMap<>();
                response.put("message", "Logged out successfully");
                response.put("note", "Token has been invalidated and cannot be used again");
                return ResponseEntity.ok(response);
            } catch (Exception e) {
                log.warn("Error blacklisting token during logout: {}", e.getMessage());
                // Still return success even if blacklisting fails
                Map<String, String> response = new HashMap<>();
                response.put("message", "Logged out successfully");
                response.put("note", "Please discard the JWT token on client side");
                return ResponseEntity.ok(response);
            }
        } else {
            log.info("Logout called without Authorization header");
            Map<String, String> response = new HashMap<>();
            response.put("message", "Logged out successfully");
            response.put("note", "No token provided - please discard any stored tokens on client side");
            return ResponseEntity.ok(response);
        }
    }

}

