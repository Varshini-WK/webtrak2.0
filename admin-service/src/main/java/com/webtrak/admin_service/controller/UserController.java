package com.webtrak.admin_service.controller;

import com.webtrak.admin_service.dto.request.AssignRoleRequest;
import com.webtrak.admin_service.dto.request.UpdateUserRequest;
import com.webtrak.admin_service.dto.request.UserSearchRequest;
import com.webtrak.admin_service.dto.response.UserListResponse;
import com.webtrak.admin_service.dto.response.UserResponse;
import com.webtrak.admin_service.service.FileUploadService;
import com.webtrak.admin_service.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * User Controller
 * REST API endpoints for user management
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "User Management", description = "APIs for user management operations")
public class UserController {

    private final UserService userService;
    private final FileUploadService fileUploadService;

    /**
     * Get user by email or employee ID
     */
    @GetMapping("/search")
    @Operation(summary = "Get user by email or employee ID")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<UserResponse> getUserByEmailOrEmployeeId(
            @RequestParam String emailOrEmployeeId) {
        UserResponse response = userService.getUserByEmailOrEmployeeId(emailOrEmployeeId);
        return ResponseEntity.ok(response);
    }

    /**
     * Get user by ID
     */
    @GetMapping("/{id}")
    @Operation(summary = "Get user by ID")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<UserResponse> getUserById(@PathVariable Long id) {
        UserResponse response = userService.getUserById(id);
        return ResponseEntity.ok(response);
    }

    /**
     * Update user profile
     * Users can update their own profile
     * HR can update employee profiles
     */
    @PutMapping("/{id}")
    @Operation(summary = "Update user profile", description = "Users can update their own profile. HR can update employee profiles.")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<UserResponse> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserRequest request,
            Authentication authentication) {
        String currentUserEmail = authentication.getName();
        UserResponse response = userService.updateUser(id, request, currentUserEmail);
        return ResponseEntity.ok(response);
    }

    /**
     * Assign role to user
     * Only ADMIN or HR can assign roles
     */
    @PostMapping("/{id}/roles")
    @Operation(summary = "Assign role to user", description = "Only ADMIN or HR can assign roles. Only HR and ADMIN roles can be assigned via API.")
    @SecurityRequirement(name = "bearerAuth")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    public ResponseEntity<UserResponse> assignRole(
            @PathVariable Long id,
            @Valid @RequestBody AssignRoleRequest request,
            Authentication authentication) {
        String currentUserEmail = authentication.getName();
        UserResponse response = userService.assignRole(id, request, currentUserEmail);
        return ResponseEntity.ok(response);
    }

    /**
     * Search users with pagination
     * HR can view all employee profiles with pagination
     */
    @GetMapping
    @Operation(summary = "Search users with pagination", description = "HR can view all employee profiles with pagination. Filter by search term, user type, status.")
    @SecurityRequirement(name = "bearerAuth")
    @PreAuthorize("hasRole('HR')")
    public ResponseEntity<UserListResponse> searchUsers(
            @ModelAttribute UserSearchRequest request) {
        UserListResponse response = userService.searchUsers(request);
        return ResponseEntity.ok(response);
    }

    /**
     * Upload profile picture
     */
    @PostMapping(value = "/{id}/profile-picture", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload profile picture", description = "Users can upload their own profile picture. Max file size: 10MB.")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<UserResponse> uploadProfilePicture(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            Authentication authentication) {
        try {
            String fileUrl = fileUploadService.uploadProfilePicture(file, id);
            UserResponse response = userService.uploadProfilePicture(id, fileUrl);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error uploading profile picture: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

}

