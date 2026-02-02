package com.webtrak.employee_service.repository;

import com.webtrak.employee_service.entity.Leave;
import com.webtrak.employee_service.enum_.LeaveType;
import com.webtrak.employee_service.enum_.RequestStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

/**
 * Repository for Leave entity
 */
@Repository
public interface LeaveRepository extends JpaRepository<Leave, Long> {

    List<Leave> findByUserId(Long userId);

    Page<Leave> findByUserId(Long userId, Pageable pageable);

    @Query("SELECT l FROM Leave l WHERE " +
           "l.userId = :userId AND " +
           "l.status IN :statuses AND " +
           "((l.fromDate <= :toDate AND l.toDate >= :fromDate))")
    List<Leave> findOverlappingLeaves(
            @Param("userId") Long userId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("statuses") List<RequestStatus> statuses
    );

    @Query("SELECT l FROM Leave l WHERE " +
           "(:userId IS NULL OR l.userId = :userId) AND " +
           "(:leaveType IS NULL OR l.leaveType = :leaveType) AND " +
           "(:status IS NULL OR l.status = :status) AND " +
           "(:fromDate IS NULL OR l.fromDate >= :fromDate) AND " +
           "(:toDate IS NULL OR l.toDate <= :toDate)")
    Page<Leave> searchLeaves(
            @Param("userId") Long userId,
            @Param("leaveType") LeaveType leaveType,
            @Param("status") RequestStatus status,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable
    );

    @Query("SELECT l FROM Leave l WHERE " +
           "l.fromDate = :date AND " +
           "l.status = :status AND " +
           "l.leaveType IN :leaveTypes")
    List<Leave> findPendingLeavesStartingToday(
            @Param("date") LocalDate date,
            @Param("status") RequestStatus status,
            @Param("leaveTypes") List<LeaveType> leaveTypes
    );

    @Query(value = "SELECT COALESCE(SUM(l.leave_days), 0) FROM leaves l WHERE " +
           "l.user_id = :userId AND " +
           "l.status = CAST(:status AS text) AND " +
           "EXTRACT(YEAR FROM l.from_date) = :year AND " +
           "EXTRACT(MONTH FROM l.from_date) = :month",
           nativeQuery = true)
    Double getTotalLeaveDaysByUserAndMonth(
            @Param("userId") Long userId,
            @Param("status") RequestStatus status,
            @Param("year") Integer year,
            @Param("month") Integer month
    );

    @Query(value = "SELECT COALESCE(SUM(l.leave_days), 0) FROM leaves l WHERE " +
           "l.user_id = :userId AND " +
           "l.status = CAST(:status AS text) AND " +
           "EXTRACT(YEAR FROM l.from_date) = :year",
           nativeQuery = true)
    Double getTotalLeaveDaysByUserAndYear(
            @Param("userId") Long userId,
            @Param("status") RequestStatus status,
            @Param("year") Integer year
    );
}

