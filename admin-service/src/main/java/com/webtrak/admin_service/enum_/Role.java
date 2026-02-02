package com.webtrak.admin_service.enum_;

/**
 * Role Enumeration
 * Global roles: ADMIN, HR
 * Project roles: MANAGER (assigned per project)
 * Default role: EMPLOYEE
 * 
 * Note: These enum values match the role names in the database (auth-service).
 * Spring Security expects roles with "ROLE_" prefix, which is added by JwtAuthenticationFilter.
 */
public enum Role {
    ADMIN,
    HR,
    MANAGER,
    EMPLOYEE  // Changed from ROLE_EMPLOYEE to match auth-service and database
}

