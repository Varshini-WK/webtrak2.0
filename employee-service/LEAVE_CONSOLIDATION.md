# Leave Table Consolidation

## Overview

All leave-related tables have been consolidated into a single `leaves` table that links to the `users` table via `user_id` foreign key.

## Changes Made

### Removed Tables
- ❌ `leave_requests` - Consolidated into `leaves`
- ❌ `leave_balances` - Balance calculated from `leaves` table
- ❌ `leave_transactions` - No longer needed
- ❌ `leave_approvals` - Approval info stored in `leaves` table

### New Table: `leaves`

**Single consolidated table for all leave operations:**

**Columns:**
- `id` (BIGSERIAL, PRIMARY KEY)
- `user_id` (BIGINT, NOT NULL) - Foreign key to `users` table
- `leave_type` (VARCHAR) - LEAVE, WFH, COMP_OFF
- `from_date` (DATE, NOT NULL)
- `to_date` (DATE, NOT NULL)
- `is_half_day` (BOOLEAN, DEFAULT false)
- `comments` (VARCHAR(500))
- `status` (VARCHAR, NOT NULL, DEFAULT 'PENDING') - PENDING, APPROVED, REJECTED
- `reference_file_url` (VARCHAR)
- `leave_days` (DOUBLE PRECISION) - Calculated leave days
- **Approval fields:**
  - `approver_id` (BIGINT) - User ID of approver
  - `approver_type` (VARCHAR) - MANAGER, HR, SYSTEM, ADMIN
  - `project_id` (BIGINT) - For manager approvals
  - `rejection_message` (VARCHAR(500))
  - `approved_at` (TIMESTAMP)
- `created_at` (TIMESTAMP, NOT NULL)
- `updated_at` (TIMESTAMP)

**Indexes:**
- `idx_leaves_user_id` on `user_id`
- `idx_leaves_status` on `status`
- `idx_leaves_from_date` on `from_date`
- `idx_leaves_approver_id` on `approver_id`

## Benefits

1. **Simplified Schema:** One table instead of four
2. **Direct Relationship:** Direct link to `users` table via `user_id`
3. **All-in-One:** Request, approval, and tracking in single table
4. **Easier Queries:** No complex joins needed
5. **Better Performance:** Fewer tables to join

## How It Works

### Leave Balance Calculation
- **Before:** Stored in `leave_balances` table
- **Now:** Calculated dynamically from `leaves` table:
  - Allocated leaves = 1.5 days × months (Jan to current month)
  - Used leaves = SUM of `leave_days` where `status = APPROVED`
  - Balance = Allocated - Used

### Approval Workflow
- **Before:** Separate `leave_approvals` table with multiple records
- **Now:** Approval info stored directly in `leaves` table:
  - `approver_id` - Who approved
  - `approver_type` - MANAGER, HR, SYSTEM
  - `approved_at` - When approved
  - `rejection_message` - If rejected

### Leave Transactions
- **Before:** Separate `leave_transactions` table for audit trail
- **Now:** All leave records in `leaves` table serve as transaction history
- Awarded leaves are stored as COMP_OFF type with status APPROVED

## Updated Code

### Entity
- ✅ `Leave.java` - New consolidated entity

### Repository
- ✅ `LeaveRepository.java` - Replaces all old repositories
- ❌ `LeaveRequestRepository.java` - Deleted
- ❌ `LeaveBalanceRepository.java` - Deleted
- ❌ `LeaveTransactionRepository.java` - Deleted
- ❌ `LeaveApprovalRepository.java` - Deleted

### Service
- ✅ `LeaveService.java` - Updated to use consolidated `Leave` entity
- Balance calculation now done dynamically
- Approval info stored directly in Leave entity

### Scheduler
- ✅ `LeaveScheduler.java` - Updated to use `LeaveRepository`
- Auto-approval updates Leave entity directly

### DTO
- ✅ `LeaveRequestResponse.java` - Added approval fields

## Migration Notes

If you have existing data in the old tables:

1. **Export data from old tables:**
   ```sql
   -- Export leave_requests
   -- Export leave_approvals (join with leave_requests)
   -- Export leave_balances (for reference)
   ```

2. **Import into new `leaves` table:**
   ```sql
   -- Insert from leave_requests
   INSERT INTO leaves (user_id, leave_type, from_date, to_date, ...)
   SELECT user_id, leave_type, from_date, to_date, ...
   FROM leave_requests;
   
   -- Update approval info from leave_approvals
   UPDATE leaves l
   SET approver_id = la.approver_id,
       approver_type = la.approver_type,
       ...
   FROM leave_approvals la
   WHERE l.id = la.request_id;
   ```

3. **Drop old tables:**
   ```sql
   DROP TABLE IF EXISTS leave_approvals;
   DROP TABLE IF EXISTS leave_transactions;
   DROP TABLE IF EXISTS leave_balances;
   DROP TABLE IF EXISTS leave_requests;
   ```

## API Compatibility

All API endpoints remain the same:
- `POST /api/leaves` - Create leave
- `GET /api/leaves` - Get leaves
- `PUT /api/leaves/{id}` - Update leave
- `DELETE /api/leaves/{id}` - Delete leave
- `POST /api/leaves/{id}/approve` - Approve/reject
- `GET /api/leaves/balance` - Get balance (now calculated)
- `POST /api/leaves/award` - Award leaves (creates Leave record)

## Database Schema

The `leaves` table is created in the `public` schema, shared with:
- `users` table (from admin-service)
- `projects` table (from admin-service)
- `allocations` table (from admin-service)
- `time_logs` table (from employee-service)

## Relationship

```
users (admin-service)
  └── user_id (FK)
      └── leaves (employee-service)
          ├── approver_id → users.id (FK)
          └── project_id → projects.id (FK, optional)
```

