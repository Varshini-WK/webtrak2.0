package com.webtrak.admin_service.config;

import com.webtrak.admin_service.entity.Role;
import com.webtrak.admin_service.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Data Initializer
 * Initializes default roles in the database on application startup
 * Ensures roles table has ADMIN, HR, EMPLOYEE, MANAGER roles
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final RoleRepository roleRepository;

    @Override
    @Transactional
    public void run(String... args) {
        initializeRoles();
    }

    private void initializeRoles() {
        String[] roleNames = {"ADMIN", "HR", "EMPLOYEE", "MANAGER"};

        for (String roleName : roleNames) {
            if (roleRepository.findByRoleName(roleName).isEmpty()) {
                Role role = Role.builder()
                        .roleName(roleName)
                        .build();
                roleRepository.save(role);
                log.info("Created role: {}", roleName);
            } else {
                log.debug("Role {} already exists", roleName);
            }
        }
        log.info("Role initialization completed");
    }
}

