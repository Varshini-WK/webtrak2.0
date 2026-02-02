package com.webtrak.employee_service.controller;

import com.webtrak.employee_service.dto.request.ApproveTimeLogRequest;
import com.webtrak.employee_service.dto.request.CreateTimeLogRequest;
import com.webtrak.employee_service.dto.response.TimeLogResponse;
import com.webtrak.employee_service.enum_.TimeLogStatus;
import com.webtrak.employee_service.service.TimeLogService;
import com.webtrak.employee_service.util.JwtUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/timelogs")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Time Log Management", description = "APIs for time logging operations")
public class TimeLogController {

    private final TimeLogService timeLogService;
    private final JwtUtil jwtUtil;

    private Long getUserIdFromHeader(String authHeader) {
        String token = authHeader.replace("Bearer ", "");
        return jwtUtil.getUserIdFromToken(token);
    }

    private List<String> getRolesFromHeader(String authHeader) {
        String token = authHeader.replace("Bearer ", "");
        return jwtUtil.getRolesFromToken(token);
    }

    @PostMapping
    @Operation(summary = "Create time log entry", description = "Employees can log time for allocated projects")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<TimeLogResponse> createTimeLog(
            @Valid @RequestBody CreateTimeLogRequest request,
            @RequestHeader("Authorization") String authHeader) {

        Long userId = getUserIdFromHeader(authHeader);
        TimeLogResponse response = timeLogService.createTimeLog(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{id}/approve")
    @Operation(summary = "Approve/reject time log", description = "Only project manager can approve/reject")
    @SecurityRequirement(name = "bearerAuth")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<TimeLogResponse> approveTimeLog(
            @PathVariable Long id,
            @Valid @RequestBody ApproveTimeLogRequest request,
            @RequestHeader("Authorization") String authHeader) {

        Long approverId = getUserIdFromHeader(authHeader);
        TimeLogResponse response = timeLogService.approveTimeLog(id, request, approverId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/batch-approve")
    @Operation(summary = "Batch approve/reject time logs", description = "Approve/reject multiple time logs by date range")
    @SecurityRequirement(name = "bearerAuth")
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<Void> batchApproveTimeLogs(
            @RequestParam Long userId,
            @RequestParam Long projectId,
            @RequestParam LocalDate fromDate,
            @RequestParam LocalDate toDate,
            @Valid @RequestBody ApproveTimeLogRequest request,
            @RequestHeader("Authorization") String authHeader) {

        Long approverId = getUserIdFromHeader(authHeader);
        timeLogService.batchApproveTimeLogs(userId, projectId, fromDate, toDate, request, approverId);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update time log", description = "Employee can edit own time log if status is SUBMITTED")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<TimeLogResponse> updateTimeLog(
            @PathVariable Long id,
            @Valid @RequestBody CreateTimeLogRequest request,
            @RequestHeader("Authorization") String authHeader) {

        Long userId = getUserIdFromHeader(authHeader);
        TimeLogResponse response = timeLogService.updateTimeLog(id, request, userId);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete time log", description = "Employee can delete own time log")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<Void> deleteTimeLog(
            @PathVariable Long id,
            @RequestHeader("Authorization") String authHeader) {

        Long userId = getUserIdFromHeader(authHeader);
        timeLogService.deleteTimeLog(id, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    @Operation(summary = "Get time logs", description = "Employee can view own, Manager can view team, HR can view all")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<Page<TimeLogResponse>> getTimeLogs(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long projectId,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(required = false) TimeLogStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestHeader("Authorization") String authHeader) {

        if (userId == null) {
            userId = getUserIdFromHeader(authHeader);
        }

        Page<TimeLogResponse> response = timeLogService.getTimeLogsByUser(
                userId, projectId, fromDate, toDate, status, page, size);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/project/{projectId}")
    @Operation(summary = "Get time logs by project", description = "Manager can view time logs for their projects")
    @SecurityRequirement(name = "bearerAuth")
    @PreAuthorize("hasAnyRole('MANAGER', 'HR')")
    public ResponseEntity<Page<TimeLogResponse>> getTimeLogsByProject(
            @PathVariable Long projectId,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(required = false) TimeLogStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Page<TimeLogResponse> response = timeLogService.getTimeLogsByProject(
                projectId, fromDate, toDate, status, page, size);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/total-hours")
    @Operation(summary = "Get total hours logged per day")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<Double> getTotalHoursByDate(
            @RequestParam(required = false) Long userId,
            @RequestParam LocalDate date,
            @RequestHeader("Authorization") String authHeader) {

        if (userId == null) {
            userId = getUserIdFromHeader(authHeader);
        }

        Double totalHours = timeLogService.getTotalHoursByDate(userId, date);
        return ResponseEntity.ok(totalHours);
    }
}
