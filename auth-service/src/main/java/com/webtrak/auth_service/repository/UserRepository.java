package com.webtrak.auth_service.repository;

import com.webtrak.auth_service.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * User Repository
 * Data access layer for User entity
 */
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * Find user by email
     */
    Optional<User> findByEmail(String email);

    /**
     * Check if user exists by email
     */
    boolean existsByEmail(String email);

    /**
     * Check if user exists by employee ID
     */
    boolean existsByEmployeeId(String employeeId);

    /**
     * Find user by employee ID
     */
    Optional<User> findByEmployeeId(String employeeId);
}

