package com.webtrak.employee_service.entity;

import com.webtrak.employee_service.enum_.LeaveType;
import com.webtrak.employee_service.enum_.RequestStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Leave Entity
 * Consolidated entity for all leave operations - requests, approvals, and tracking
 * Links to users table via user_id foreign key
 */
@Entity
@Table(name = "leaves", indexes = {
    @Index(name = "idx_leaves_user_id", columnList = "user_id"),
    @Index(name = "idx_leaves_status", columnList = "status"),
    @Index(name = "idx_leaves_from_date", columnList = "from_date"),
    @Index(name = "idx_leaves_approver_id", columnList = "approver_id")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Leave {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId; // Foreign key to users table

    @Enumerated(EnumType.STRING)
    @Column(name = "leave_type", nullable = false)
    private LeaveType leaveType; // LEAVE, WFH, COMP_OFF

    @Column(name = "from_date", nullable = false)
    private LocalDate fromDate;

    @Column(name = "to_date", nullable = false)
    private LocalDate toDate;

    @Column(name = "is_half_day")
    @Builder.Default
    private Boolean isHalfDay = false;

    @Column(name = "comments", length = 500)
    private String comments;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    @Builder.Default
    private RequestStatus status = RequestStatus.PENDING; // PENDING, APPROVED, REJECTED

    @Column(name = "reference_file_url")
    private String referenceFileUrl;

    // Approval fields
    @Column(name = "approver_id")
    private Long approverId; // User ID of approver (Manager or HR)

    @Column(name = "approver_type")
    private String approverType; // MANAGER, HR, SYSTEM

    @Column(name = "project_id")
    private Long projectId; // For manager approvals - which project's manager approved

    @Column(name = "rejection_message", length = 500)
    private String rejectionMessage;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "leave_days")
    private Double leaveDays; // Calculated leave days for this request

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}

