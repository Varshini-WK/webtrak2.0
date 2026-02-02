package com.webtrak.auth_service.service;

import com.webtrak.auth_service.dto.request.SignupRequest;
import com.webtrak.auth_service.dto.response.LoginResponse;
import com.webtrak.auth_service.dto.response.SignupResponse;
import com.webtrak.auth_service.entity.Role;
import com.webtrak.auth_service.entity.User;
import com.webtrak.auth_service.enum_.UserType;
import com.webtrak.auth_service.exception.UnauthorizedException;
import com.webtrak.auth_service.repository.RoleRepository;
import com.webtrak.auth_service.repository.UserRepository;
import com.webtrak.auth_service.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

/**
 * Authentication Service
 * Handles user authentication, JWT token generation, and user management
 * All operations are performed directly in this service (no external service calls)
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${jwt.expiration}")
    private Long jwtExpiration;

    /**
     * Login user
     * Validates credentials from database and returns JWT token
     */
    public LoginResponse login(String email, String password) {
        log.info("Authenticating user with email: {}", email);

        // Find user by email - role is eagerly fetched
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));
        
        // Log role for debugging
        String roleName = user.getRole() != null ? user.getRole().getRoleName() : "NONE";
        log.debug("User {} has role: {}", email, roleName);

        // Validate password
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            log.warn("Invalid password attempt for user: {}", email);
            throw new UnauthorizedException("Invalid email or password");
        }

        // Check if user is active
        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new UnauthorizedException("User account is inactive");
        }

        // Extract role
        String role = user.getRole() != null ? user.getRole().getRoleName() : "";

        // Generate JWT token
        String token = jwtUtil.generateToken(email, user.getId(), role);

        // Convert role to Set<String> for response
        Set<String> roleNames = new HashSet<>();
        if (user.getRole() != null) {
            roleNames.add(user.getRole().getRoleName());
        }

        log.info("User {} logged in successfully with role: {}", email, role);

        return LoginResponse.builder()
                .token(token)
                .email(user.getEmail())
                .userId(user.getId())
                .roles(roleNames)
                .tokenType("Bearer")
                .expiresIn(jwtExpiration)
                .build();
    }

    /**
     * Signup/Register new user
     * Creates user in database and returns success response
     * Only ADMIN role can create users
     */
    @Transactional
    public SignupResponse signup(SignupRequest request, String authHeader) {
        log.info("Signing up new user with email: {}", request.getEmail());

        // Validate ADMIN role from JWT
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new UnauthorizedException("Authorization token is required");
        }

        String token = authHeader.substring(7);
        
        // Check if user has ADMIN role
        if (!jwtUtil.hasRole(token, "ADMIN")) {
            log.warn("Unauthorized signup attempt - user does not have ADMIN role");
            throw new UnauthorizedException("Only users with ADMIN role can create new users");
        }

        log.info("Admin user creating new user account");

        // Check if user already exists
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("User with this email already exists");
        }

        if (userRepository.existsByEmployeeId(request.getEmployeeId())) {
            throw new IllegalArgumentException("User with this employee ID already exists");
        }

        // Get default role (EMPLOYEE)
        Role defaultRole = roleRepository.findByRoleName("EMPLOYEE")
                .orElseThrow(() -> new IllegalStateException("EMPLOYEE role not found in database. Please initialize roles."));

        // Create new user
        User user = User.builder()
                .employeeId(request.getEmployeeId())
                .email(request.getEmail())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .userType(request.getUserType() != null ? request.getUserType() : UserType.EMPLOYEE)
                .status("ACTIVE")
                .phone(request.getPhone())
                .department(request.getDepartment())
                .designation(request.getDesignation())
                .role(defaultRole)
                .build();

        // Save user to database
        user = userRepository.save(user);

        log.info("User signed up successfully with ID: {}", user.getId());
        
        return SignupResponse.builder()
                .message("User registered successfully")
                .userId(user.getId())
                .email(user.getEmail())
                .note("Please login to continue")
                .build();
    }

}
//forgotpassword
