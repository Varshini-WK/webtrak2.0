package com.webtrak.employee_service.service;

import com.webtrak.employee_service.dto.request.ApproveLeaveRequest;
import com.webtrak.employee_service.dto.request.CreateLeaveRequest;
import com.webtrak.employee_service.dto.response.LeaveBalanceResponse;
import com.webtrak.employee_service.dto.response.LeaveRequestResponse;
import com.webtrak.employee_service.entity.Leave;
import com.webtrak.employee_service.enum_.LeaveType;
import com.webtrak.employee_service.enum_.RequestStatus;
import com.webtrak.employee_service.exception.ResourceNotFoundException;
import com.webtrak.employee_service.exception.UnauthorizedException;
import com.webtrak.employee_service.repository.LeaveRepository;
import com.webtrak.employee_service.util.KafkaProducerUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Leave Service
 * Handles leave requests, approvals, and balance management using consolidated Leave entity
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LeaveService {

    private final LeaveRepository leaveRepository;
    private final KafkaProducerUtil kafkaProducerUtil;

    // Monthly leave allocation (1.5 days per month)
    private static final double MONTHLY_LEAVE_ALLOCATION = 1.5;
    // Maximum borrow limit
    private static final double MAX_BORROW_LIMIT = -3.0;

    /**
     * Create leave request
     * All employees can apply for leave
     * userId MUST come from JWT token (auth-service userId), never from database lookup
     */
    @Transactional
    public LeaveRequestResponse createLeaveRequest(CreateLeaveRequest request, Long jwtUserId) {
        log.info("Creating leave request - JWT userId: {}", jwtUserId);

        // CRITICAL: Use JWT userId directly - do NOT lookup or transform
        // This ensures Leave.userId always matches auth-service userId
        Long userId = jwtUserId;
        
        // Validate dates
        if (request.getToDate().isBefore(request.getFromDate())) {
            throw new IllegalArgumentException("End date must be after start date");
        }

        // Half-day leave allowed only for single day
        if (request.getIsHalfDay() && !request.getFromDate().equals(request.getToDate())) {
            throw new IllegalArgumentException("Half-day leave allowed only for single day");
        }

        // Check for overlapping pending/approved requests
        List<Leave> overlapping = leaveRepository.findOverlappingLeaves(
                userId,
                request.getFromDate(),
                request.getToDate(),
                Arrays.asList(RequestStatus.PENDING, RequestStatus.APPROVED)
        );

        if (!overlapping.isEmpty()) {
            throw new IllegalArgumentException("Cannot apply if another pending/approved leave exists for same period");
        }

        // Calculate leave days
        double leaveDays = calculateLeaveDays(request.getFromDate(), request.getToDate(), request.getIsHalfDay());

        // Validate leave balance (can borrow up to -3 days)
        double currentBalance = getCurrentLeaveBalance(userId);
        if (currentBalance - leaveDays < MAX_BORROW_LIMIT) {
            throw new IllegalArgumentException("Leave balance insufficient. Can borrow up to -3 days maximum.");
        }

        // Create leave request - ALWAYS use JWT userId
        Leave leave = Leave.builder()
                .userId(userId)  // JWT userId from auth-service
                .leaveType(request.getLeaveType())
                .fromDate(request.getFromDate())
                .toDate(request.getToDate())
                .isHalfDay(request.getIsHalfDay())
                .comments(request.getComments())
                .referenceFileUrl(request.getReferenceFileUrl())
                .status(RequestStatus.PENDING)
                .leaveDays(leaveDays)
                .build();

        // Log before save to verify userId
        log.info("JWT userId: {}, Leave.userId before save: {}", jwtUserId, leave.getUserId());

        Leave savedLeave = leaveRepository.save(leave);

        // Publish event to notify managers and HR
        kafkaProducerUtil.sendMessage("leave.requested",
                savedLeave.getId().toString(),
                "Leave request created: " + savedLeave.getId());

        log.info("Leave request created successfully with ID: {}", savedLeave.getId());
        return mapToResponse(savedLeave);
    }

    /**
     * Approve/reject leave request
     * Two-level approval: Manager → HR (final)
     */
    @Transactional
    public LeaveRequestResponse approveLeaveRequest(Long leaveId, ApproveLeaveRequest request, Long approverId, String approverType) {
        log.info("Processing leave approval for leave ID: {} by {} {}", leaveId, approverType, approverId);

        Leave leave = leaveRepository.findById(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found with ID: " + leaveId));

        // Self-approval not allowed
        if (leave.getUserId().equals(approverId)) {
            throw new UnauthorizedException("Self-approval not allowed");
        }

        // Check if already approved/rejected by same person
        if (leave.getApproverId() != null && leave.getApproverId().equals(approverId) && 
            leave.getApproverType() != null && leave.getApproverType().equals(approverType)) {
            throw new IllegalArgumentException("Cannot approve/reject same request twice by same person");
        }

        // If HR rejects, no one else can approve (except HR can change it)
        if (leave.getStatus() == RequestStatus.REJECTED && !approverType.equals("HR")) {
            throw new UnauthorizedException("Request already rejected by HR. Only HR can change it.");
        }

        // Update approval fields
        leave.setApproverId(approverId);
        leave.setApproverType(approverType);
        leave.setProjectId(request.getProjectId());

        // HR has final authority
        if (approverType.equals("HR")) {
            if (request.getIsApproved()) {
                leave.setStatus(RequestStatus.APPROVED);
                leave.setApprovedAt(LocalDateTime.now());
                leave.setRejectionMessage(null);
            } else {
                leave.setStatus(RequestStatus.REJECTED);
                leave.setApprovedAt(LocalDateTime.now());
                if (request.getRejectionMessage() == null || request.getRejectionMessage().isEmpty()) {
                    throw new IllegalArgumentException("Rejection requires a message");
                }
                leave.setRejectionMessage(request.getRejectionMessage());
            }
        } else if (approverType.equals("MANAGER")) {
            // Manager approval - keep status as PENDING until HR approves
            // Store manager approval info but don't change status
        }

        Leave updatedLeave = leaveRepository.save(leave);

        // Publish event
        kafkaProducerUtil.sendMessage("leave.approved",
                updatedLeave.getId().toString(),
                "Leave request " + (request.getIsApproved() ? "approved" : "rejected") + " by " + approverType);

        return mapToResponse(updatedLeave);
    }

    /**
     * Update leave request
     * Employee can update only own pending requests
     */
    @Transactional
    public LeaveRequestResponse updateLeaveRequest(Long leaveId, CreateLeaveRequest request, Long userId) {
        log.info("Updating leave request ID: {}", leaveId);

        Leave leave = leaveRepository.findById(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found with ID: " + leaveId));

        // Can update only own pending requests
        if (!leave.getUserId().equals(userId)) {
            throw new UnauthorizedException("You can only update your own requests");
        }

        if (leave.getStatus() != RequestStatus.PENDING) {
            throw new IllegalArgumentException("Can update only pending requests");
        }

        // Recalculate leave days
        double leaveDays = calculateLeaveDays(request.getFromDate(), request.getToDate(), request.getIsHalfDay());

        // Update fields
        leave.setFromDate(request.getFromDate());
        leave.setToDate(request.getToDate());
        leave.setIsHalfDay(request.getIsHalfDay());
        leave.setComments(request.getComments());
        leave.setReferenceFileUrl(request.getReferenceFileUrl());
        leave.setLeaveDays(leaveDays);

        Leave updatedLeave = leaveRepository.save(leave);
        return mapToResponse(updatedLeave);
    }

    /**
     * Delete leave request
     * Employee can delete own pending requests, HR can delete any
     */
    @Transactional
    public void deleteLeaveRequest(Long leaveId, Long userId, boolean isHR) {
        log.info("Deleting leave request ID: {}, userId: {}, isHR: {}", leaveId, userId, isHR);

        Leave leave = leaveRepository.findById(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found with ID: " + leaveId));

        log.info("Found leave request - Leave.userId: {}, Leave.status: {}", leave.getUserId(), leave.getStatus());

        if (!isHR && !leave.getUserId().equals(userId)) {
            log.warn("Unauthorized delete attempt - Leave.userId: {}, Request userId: {}", leave.getUserId(), userId);
            throw new UnauthorizedException("You can only delete your own requests");
        }

        if (!isHR && leave.getStatus() != RequestStatus.PENDING) {
            log.warn("Cannot delete non-pending request - Status: {}", leave.getStatus());
            throw new IllegalArgumentException("Can delete only pending requests");
        }

        try {
            leaveRepository.delete(leave);
            log.info("Leave request {} deleted successfully", leaveId);
        } catch (Exception e) {
            log.error("Error deleting leave request {}: {}", leaveId, e.getMessage(), e);
            throw e;
        }
    }

    /**
     * Get leave requests by user
     */
    public Page<LeaveRequestResponse> getLeaveRequestsByUser(Long userId, LeaveType leaveType,
                                                              LocalDate fromDate, LocalDate toDate,
                                                              int page, int size) {
        log.info("Fetching leave requests for user ID: {}", userId);
        Pageable pageable = PageRequest.of(page, size);
        Page<Leave> leaves = leaveRepository.searchLeaves(
                userId, leaveType, null, fromDate, toDate, pageable);
        return leaves.map(this::mapToResponse);
    }

    /**
     * Get leave balance
     * Calculated from approved leaves and monthly allocations
     */
    public LeaveBalanceResponse getLeaveBalance(Long userId, Integer year, Integer month) {
        log.info("Fetching leave balance for user ID: {}, year: {}, month: {}", userId, year, month);

        if (year == null) year = LocalDate.now().getYear();
        if (month == null) month = LocalDate.now().getMonthValue();

        // Calculate allocated leaves (1.5 days per month)
        double allocatedLeaves = calculateAllocatedLeaves(userId, year, month);
        
        // Calculate used leaves (approved leaves)
        Double usedLeaves = leaveRepository.getTotalLeaveDaysByUserAndMonth(userId, RequestStatus.APPROVED, year, month);
        if (usedLeaves == null) usedLeaves = 0.0;

        // Calculate balance
        double balance = allocatedLeaves - usedLeaves;

        // Separate primary (Jan-Jul) and secondary (Aug-Dec)
        double primaryLeave = 0.0;
        double secondaryLeave = 0.0;
        if (month >= 1 && month <= 7) {
            primaryLeave = balance;
        } else {
            secondaryLeave = balance;
        }

        return LeaveBalanceResponse.builder()
                .userId(userId)
                .year(year)
                .month(month)
                .primaryLeave(primaryLeave)
                .secondaryLeave(secondaryLeave)
                .carryForward(0.0) // Can be calculated from previous year if needed
                .totalBalance(balance)
                .build();
    }

    /**
     * Award leaves (Admin only)
     * Creates a leave record with status APPROVED and leave_type COMP_OFF
     */
    @Transactional
    public void awardLeaves(Long userId, Double days, String description) {
        log.info("Awarding {} days leave to user ID: {}", days, userId);

        LocalDate today = LocalDate.now();
        
        // Create a leave record for awarded leaves
        Leave awardedLeave = Leave.builder()
                .userId(userId)
                .leaveType(LeaveType.COMP_OFF)
                .fromDate(today)
                .toDate(today)
                .isHalfDay(false)
                .comments(description != null ? description : "Admin awarded leave")
                .status(RequestStatus.APPROVED)
                .leaveDays(days)
                .approverId(0L) // SYSTEM
                .approverType("ADMIN")
                .approvedAt(LocalDateTime.now())
                .build();

        leaveRepository.save(awardedLeave);
    }

    /**
     * Calculate leave days (excluding weekends)
     */
    private double calculateLeaveDays(LocalDate fromDate, LocalDate toDate, Boolean isHalfDay) {
        if (isHalfDay) {
            return 0.5;
        }

        long days = 0;
        LocalDate current = fromDate;
        while (!current.isAfter(toDate)) {
            if (current.getDayOfWeek() != DayOfWeek.SATURDAY && current.getDayOfWeek() != DayOfWeek.SUNDAY) {
                days++;
            }
            current = current.plusDays(1);
        }
        return days;
    }

    /**
     * Get current leave balance
     * Calculated from monthly allocations minus approved leaves
     */
    private double getCurrentLeaveBalance(Long userId) {
        LocalDate now = LocalDate.now();
        int year = now.getYear();
        int month = now.getMonthValue();

        // Calculate allocated leaves
        double allocatedLeaves = calculateAllocatedLeaves(userId, year, month);
        
        // Calculate used leaves (approved leaves for current year)
        Double usedLeaves = leaveRepository.getTotalLeaveDaysByUserAndYear(userId, RequestStatus.APPROVED, year);
        if (usedLeaves == null) usedLeaves = 0.0;

        return allocatedLeaves - usedLeaves;
    }

    /**
     * Calculate allocated leaves for user
     * 1.5 days per month from Jan to current month
     */
    private double calculateAllocatedLeaves(Long userId, Integer year, Integer month) {
        // For simplicity, calculate 1.5 days per month from Jan to current month
        // In production, this should track actual monthly allocations
        return month * MONTHLY_LEAVE_ALLOCATION;
    }

    /**
     * Map Leave entity to LeaveRequestResponse DTO
     */
    private LeaveRequestResponse mapToResponse(Leave leave) {
        return LeaveRequestResponse.builder()
                .id(leave.getId())
                .userId(leave.getUserId())
                .leaveType(leave.getLeaveType())
                .fromDate(leave.getFromDate())
                .toDate(leave.getToDate())
                .isHalfDay(leave.getIsHalfDay())
                .comments(leave.getComments())
                .status(leave.getStatus())
                .referenceFileUrl(leave.getReferenceFileUrl())
                .approverId(leave.getApproverId())
                .approverType(leave.getApproverType())
                .rejectionMessage(leave.getRejectionMessage())
                .approvedAt(leave.getApprovedAt())
                .createdAt(leave.getCreatedAt())
                .updatedAt(leave.getUpdatedAt())
                .build();
    }
}
