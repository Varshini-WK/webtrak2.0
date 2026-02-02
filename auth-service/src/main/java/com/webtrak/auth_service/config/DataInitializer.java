package com.webtrak.auth_service.config;

import com.webtrak.auth_service.entity.Role;
import com.webtrak.auth_service.entity.User;
import com.webtrak.auth_service.enum_.UserType;
import com.webtrak.auth_service.repository.RoleRepository;
import com.webtrak.auth_service.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;

/**
 * Data Initializer
 * Initializes default roles and first admin user in the database on application startup
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${admin.email:admin@webtrak.com}")
    private String adminEmail;

    @Value("${admin.password:Admin@123}")
    private String adminPassword;

    @Value("${admin.employeeId:ADMIN001}")
    private String adminEmployeeId;

    @Override
    @Transactional
    public void run(String... args) {
        initializeRoles();
        initializeAdminUser();
    }

    private void initializeRoles() {
        String[] roleNames = {"ADMIN", "HR", "EMPLOYEE", "MANAGER"};

        for (String roleName : roleNames) {
            if (!roleRepository.findByRoleName(roleName).isPresent()) {
                Role role = Role.builder()
                        .roleName(roleName)
                        .build();
                roleRepository.save(role);
                log.info("Created role: {}", roleName);
            }
        }
        log.info("Role initialization completed");
    }

    private void initializeAdminUser() {
        // Check if admin user already exists
        if (userRepository.findByEmail(adminEmail).isPresent()) {
            log.info("Admin user already exists: {}", adminEmail);
            return;
        }

        // Get ADMIN role
        Role adminRole = roleRepository.findByRoleName("ADMIN")
                .orElseThrow(() -> new IllegalStateException("ADMIN role not found"));

        // Check if any admin user exists (to ensure only one admin)
        long adminCount = userRepository.findAll().stream()
                .filter(user -> user.getRole() != null && "ADMIN".equals(user.getRole().getRoleName()))
                .count();

        if (adminCount > 0) {
            log.warn("Admin user already exists. Skipping admin creation to maintain single admin policy.");
            return;
        }

        // Create first admin user
        User admin = User.builder()
                .employeeId(adminEmployeeId)
                .email(adminEmail)
                .passwordHash(passwordEncoder.encode(adminPassword))
                .firstName("Admin")
                .lastName("User")
                .userType(UserType.EMPLOYEE)
                .status("ACTIVE")
                .role(adminRole)
                .build();

        admin = userRepository.save(admin);
        
        // Refresh to ensure role is loaded
        userRepository.flush();

        log.info("Created default admin user: {} (password: {})", adminEmail, adminPassword);
        log.info("Admin user has role: {}", admin.getRole() != null ? admin.getRole().getRoleName() : "NONE");
        log.warn("⚠️  IMPORTANT: Change the default admin password after first login!");
    }
}

