# Employee Service - Database Schema

## Database Configuration

- **Database:** `webtrak` (PostgreSQL)
- **Schema:** `public` (shared with admin-service and auth-service)
- **DDL Mode:** `update` (tables created/updated automatically on startup)

## Tables Created

The following tables will be automatically created in the `public` schema when the employee-service starts:

### 1. `leave_requests`
**Purpose:** Stores employee leave requests

**Columns:**
- `id` (BIGSERIAL, PRIMARY KEY)
- `user_id` (BIGINT, NOT NULL) - References user from admin-service
- `leave_type` (VARCHAR, NOT NULL) - LEAVE, WFH, COMP_OFF
- `from_date` (DATE, NOT NULL)
- `to_date` (DATE, NOT NULL)
- `is_half_day` (BOOLEAN, DEFAULT false)
- `comments` (VARCHAR(200))
- `status` (VARCHAR, NOT NULL, DEFAULT 'PENDING') - PENDING, APPROVED, REJECTED
- `reference_file_url` (VARCHAR)
- `created_at` (TIMESTAMP, NOT NULL)
- `updated_at` (TIMESTAMP)

**Indexes:**
- `idx_leave_requests_user_id` on `user_id`
- `idx_leave_requests_status` on `status`
- `idx_leave_requests_from_date` on `from_date`

---

### 2. `leave_balances`
**Purpose:** Tracks leave balance per user per month

**Columns:**
- `id` (BIGSERIAL, PRIMARY KEY)
- `user_id` (BIGINT, NOT NULL) - References user from admin-service
- `year` (INTEGER, NOT NULL)
- `month` (INTEGER, NOT NULL) - 1-12
- `primary_leave` (DOUBLE PRECISION, DEFAULT 0.0) - Jan-Jul: 1.5 days/month
- `secondary_leave` (DOUBLE PRECISION, DEFAULT 0.0) - Aug-Dec: 1.5 days/month
- `carry_forward` (DOUBLE PRECISION, DEFAULT 0.0) - From previous year
- `created_at` (TIMESTAMP, NOT NULL)
- `updated_at` (TIMESTAMP)

**Indexes:**
- `idx_leave_balances_user_year_month` on `(user_id, year, month)` - Unique constraint for one balance per user/month

---

### 3. `leave_transactions`
**Purpose:** Transaction history for all leave changes (deductions, awards, reversals)

**Columns:**
- `id` (BIGSERIAL, PRIMARY KEY)
- `user_id` (BIGINT, NOT NULL) - References user from admin-service
- `request_id` (BIGINT) - References leave_requests.id (nullable for manual awards)
- `transaction_type` (VARCHAR, NOT NULL) - DEDUCTION, AWARD, REVERT
- `primary_leave_change` (DOUBLE PRECISION) - Positive for award, negative for deduction
- `secondary_leave_change` (DOUBLE PRECISION)
- `description` (VARCHAR)
- `created_at` (TIMESTAMP, NOT NULL)

**Indexes:**
- `idx_leave_transactions_user_id` on `user_id`
- `idx_leave_transactions_request_id` on `request_id`

---

### 4. `leave_approvals`
**Purpose:** Tracks manager and HR approvals for leave requests

**Columns:**
- `id` (BIGSERIAL, PRIMARY KEY)
- `request_id` (BIGINT, NOT NULL) - References leave_requests.id
- `approver_id` (BIGINT, NOT NULL) - User ID of approver (from admin-service)
- `approver_type` (VARCHAR, NOT NULL) - MANAGER, HR, SYSTEM
- `project_id` (BIGINT) - For manager approvals (references projects.id)
- `is_approved` (BOOLEAN, NOT NULL)
- `rejection_message` (VARCHAR)
- `created_at` (TIMESTAMP, NOT NULL)

**Indexes:**
- `idx_leave_approvals_request_id` on `request_id`
- `idx_leave_approvals_approver_id` on `approver_id`

---

### 5. `time_logs`
**Purpose:** Stores employee time log entries for projects

**Columns:**
- `id` (BIGSERIAL, PRIMARY KEY)
- `user_id` (BIGINT, NOT NULL) - References user from admin-service
- `project_id` (BIGINT, NOT NULL) - References project from admin-service
- `log_date` (DATE, NOT NULL)
- `hours` (DOUBLE PRECISION, NOT NULL) - Between 0 and 3 hours per entry
- `description` (VARCHAR)
- `status` (VARCHAR, NOT NULL, DEFAULT 'SUBMITTED') - SUBMITTED, APPROVED, REJECTED
- `created_at` (TIMESTAMP, NOT NULL)
- `updated_at` (TIMESTAMP)

**Indexes:**
- `idx_time_logs_user_project_date` on `(user_id, project_id, log_date)`
- `idx_time_logs_user_id` on `user_id`
- `idx_time_logs_project_id` on `project_id`
- `idx_time_logs_status` on `status`

---

## Relationships

### Foreign Key References (Logical)
- `leave_requests.user_id` → `users.id` (admin-service)
- `leave_balances.user_id` → `users.id` (admin-service)
- `leave_transactions.user_id` → `users.id` (admin-service)
- `leave_transactions.request_id` → `leave_requests.id`
- `leave_approvals.request_id` → `leave_requests.id`
- `leave_approvals.approver_id` → `users.id` (admin-service)
- `leave_approvals.project_id` → `projects.id` (admin-service)
- `time_logs.user_id` → `users.id` (admin-service)
- `time_logs.project_id` → `projects.id` (admin-service)

**Note:** Foreign key constraints are not enforced at database level since tables are in different services. Relationships are maintained at application level.

---

## Schema Alignment

All tables are created in the `public` schema, which is shared with:
- **admin-service:** `users`, `projects`, `allocations`, `roles`
- **auth-service:** `users`, `roles` (if using same database)

This allows:
- Direct queries across services (if needed)
- Consistent schema management
- Easier data migration and reporting

---

## Table Creation

Tables are automatically created/updated when employee-service starts with:
- `ddl-auto: update` - Creates tables if they don't exist, updates schema if entities change
- `default_schema: public` - All tables created in public schema

**To manually create tables:**
1. Start employee-service
2. Tables will be created automatically on first startup
3. Check logs for SQL DDL statements

---

## Data Integrity

### Constraints
- Primary keys on all tables
- NOT NULL constraints on required fields
- Indexes for performance optimization
- Unique constraint on `leave_balances(user_id, year, month)`

### Business Rules (Application Level)
- Leave balance cannot go below -3 days
- Half-day leave only for single day
- Time log hours: 0-3 per entry
- Overlapping leave requests prevented
- Two-level approval: Manager → HR

---

## Migration Notes

If migrating from `employee` schema to `public` schema:

1. **Backup existing data:**
   ```sql
   -- Export data from employee schema
   pg_dump -t employee.leave_requests -t employee.leave_balances ...
   ```

2. **Update application.yml:**
   - Change `default_schema: employee` to `default_schema: public`
   - Change `ddl-auto: validate` to `ddl-auto: update`

3. **Restart service:**
   - Tables will be created in public schema
   - Data can be imported if needed

4. **Verify:**
   ```sql
   SELECT table_name 
   FROM information_schema.tables 
   WHERE table_schema = 'public' 
   AND table_name LIKE 'leave_%' OR table_name LIKE 'time_%';
   ```

