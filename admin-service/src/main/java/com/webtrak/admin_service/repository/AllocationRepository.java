package com.webtrak.admin_service.repository;

import com.webtrak.admin_service.entity.Allocation;
import com.webtrak.admin_service.enum_.AllocationType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Repository for Allocation entity
 */
@Repository
public interface AllocationRepository extends JpaRepository<Allocation, Long> {

    // REFACTORED: Use relationship
    List<Allocation> findByUser_Id(Long userId);

    // REFACTORED: Use relationship
    List<Allocation> findByProject_Id(Long projectId);

    // REFACTORED: Use relationship
    List<Allocation> findByUser_IdAndIsActive(Long userId, Boolean isActive);

    // REFACTORED: Updated query to use relationships
    // Handles null projects for BENCH allocations
    @Query("SELECT a FROM Allocation a WHERE " +
           "a.user.id = :userId AND " +
           "((:projectId IS NULL AND a.project IS NULL) OR (:projectId IS NOT NULL AND a.project.id = :projectId)) AND " +
           "a.isActive = true AND " +
           "((a.startDate <= :endDate AND (a.endDate IS NULL OR a.endDate >= :startDate)))")
    List<Allocation> findOverlappingAllocations(
            @Param("userId") Long userId,
            @Param("projectId") Long projectId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    // REFACTORED: Updated query to use native SQL with proper text casting
    // Supports filtering by project code, user email, and other fields
    // Uses native SQL to handle bytea columns by converting to text using CONVERT_FROM
    // Uses PostgreSQL syntax: || for concatenation, ILIKE for case-insensitive matching
    // Note: Assumes string columns (email, employee_id, project_code, project_name) are stored as bytea
    @Query(value = "SELECT a.* FROM allocations a " +
           "LEFT JOIN projects p ON p.id = a.project_id " +
           "LEFT JOIN users u ON u.id = a.user_id " +
           "WHERE (:projectId IS NULL OR a.project_id = :projectId) AND " +
           "(:projectCode IS NULL OR CONVERT_FROM(p.project_code, 'UTF8') ILIKE '%' || :projectCode || '%') AND " +
           "(:userId IS NULL OR a.user_id = :userId) AND " +
           "(:userEmail IS NULL OR CONVERT_FROM(u.email, 'UTF8') ILIKE '%' || :userEmail || '%') AND " +
           "(:allocationType IS NULL OR a.allocation_type::text = :allocationType) AND " +
           "(:role IS NULL OR a.allocation_role = :role) AND " +
           "(:searchTerm IS NULL OR " +
           "a.user_id::text LIKE '%' || :searchTerm || '%' OR " +
           "CONVERT_FROM(u.email, 'UTF8') ILIKE '%' || :searchTerm || '%' OR " +
           "CONVERT_FROM(u.employee_id, 'UTF8') ILIKE '%' || :searchTerm || '%' OR " +
           "a.project_id::text LIKE '%' || :searchTerm || '%' OR " +
           "(a.project_id IS NOT NULL AND CONVERT_FROM(p.project_code, 'UTF8') ILIKE '%' || :searchTerm || '%') OR " +
           "(a.project_id IS NOT NULL AND CONVERT_FROM(p.project_name, 'UTF8') ILIKE '%' || :searchTerm || '%'))",
           countQuery = "SELECT COUNT(*) FROM allocations a " +
           "LEFT JOIN projects p ON p.id = a.project_id " +
           "LEFT JOIN users u ON u.id = a.user_id " +
           "WHERE (:projectId IS NULL OR a.project_id = :projectId) AND " +
           "(:projectCode IS NULL OR CONVERT_FROM(p.project_code, 'UTF8') ILIKE '%' || :projectCode || '%') AND " +
           "(:userId IS NULL OR a.user_id = :userId) AND " +
           "(:userEmail IS NULL OR CONVERT_FROM(u.email, 'UTF8') ILIKE '%' || :userEmail || '%') AND " +
           "(:allocationType IS NULL OR a.allocation_type::text = :allocationType) AND " +
           "(:role IS NULL OR a.allocation_role = :role) AND " +
           "(:searchTerm IS NULL OR " +
           "a.user_id::text LIKE '%' || :searchTerm || '%' OR " +
           "CONVERT_FROM(u.email, 'UTF8') ILIKE '%' || :searchTerm || '%' OR " +
           "CONVERT_FROM(u.employee_id, 'UTF8') ILIKE '%' || :searchTerm || '%' OR " +
           "a.project_id::text LIKE '%' || :searchTerm || '%' OR " +
           "(a.project_id IS NOT NULL AND CONVERT_FROM(p.project_code, 'UTF8') ILIKE '%' || :searchTerm || '%') OR " +
           "(a.project_id IS NOT NULL AND CONVERT_FROM(p.project_name, 'UTF8') ILIKE '%' || :searchTerm || '%'))",
           nativeQuery = true)
    Page<Allocation> searchAllocations(
            @Param("projectId") Long projectId,
            @Param("projectCode") String projectCode,
            @Param("userId") Long userId,
            @Param("userEmail") String userEmail,
            @Param("allocationType") String allocationType,
            @Param("role") String role,
            @Param("searchTerm") String searchTerm,
            Pageable pageable
    );

    @Query("SELECT a FROM Allocation a WHERE a.endDate < :today AND a.isActive = true")
    List<Allocation> findExpiredAllocations(@Param("today") LocalDate today);

    // REFACTORED: Use relationships
    Optional<Allocation> findByUser_IdAndProject_IdAndAllocationTypeAndIsActive(
            Long userId, Long projectId, AllocationType allocationType, Boolean isActive
    );

   // void save(Allocation allocation);
}

