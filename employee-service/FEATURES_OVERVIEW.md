# Employee Service - Features Overview

## 📋 Service Overview

**Port:** `8084`  
**Database:** `webtrak` (PostgreSQL)  
**Schema:** `employee`  
**Description:** Employee Management Microservice for WebTrak (Leave & Time Log Management)

---

## 🔐 Authentication & Authorization

### Authentication
- **JWT-based authentication** (shared secret with auth-service)
- Uses `JwtAuthenticationFilter` to validate JWT tokens from Authorization header
- Extracts user ID and roles from JWT token
- **No login/logout endpoints** - relies on auth-service for authentication

### Authorization
- **Role-based access control** using `@PreAuthorize` annotations
- **Roles supported:**
  - `EMPLOYEE` - Can create/update own requests
  - `MANAGER` - Can approve/reject leave and time logs
  - `HR` - Can approve/reject leaves, view all data, delete any request
  - `ADMIN` - Can award leaves

### Security Configuration
- All endpoints require authentication (except Swagger UI)
- Stateless session management
- CSRF disabled (using JWT)

---

## 📅 Leave Management Features

### 1. Leave Request Management

#### Create Leave Request
- **Endpoint:** `POST /api/leaves`
- **Access:** All employees
- **Features:**
  - Support for multiple leave types: `LEAVE`, `WFH`, `COMP_OFF`
  - Half-day leave option (only for single day)
  - Date range validation
  - Overlapping request prevention
  - Leave balance validation (can borrow up to -3 days)
  - Reference file upload support

#### Update Leave Request
- **Endpoint:** `PUT /api/leaves/{id}`
- **Access:** Employee can update own pending requests only
- **Features:**
  - Can modify dates, type, comments before approval
  - Cannot update approved/rejected requests

#### Delete Leave Request
- **Endpoint:** `DELETE /api/leaves/{id}`
- **Access:** 
  - Employee can delete own pending requests
  - HR can delete any request

#### View Leave Requests
- **Endpoint:** `GET /api/leaves`
- **Access:** All authenticated users
- **Features:**
  - Pagination support
  - Filter by user ID, leave type, date range
  - Employees see own requests
  - HR can view all requests

### 2. Leave Approval Workflow

#### Two-Level Approval System
1. **Manager Approval** (First Level)
   - Manager can approve/reject leave requests
   - Multiple managers can approve (one per project)
   - Status remains `PENDING` until HR approves

2. **HR Approval** (Final Authority)
   - HR has final authority to approve/reject
   - HR rejection is final (only HR can change it)
   - On HR approval:
     - Status changes to `APPROVED`
     - Leave balance is deducted
     - Transaction record created

#### Approve/Reject Leave
- **Endpoint:** `POST /api/leaves/{id}/approve`
- **Access:** `MANAGER` or `HR` roles
- **Features:**
  - Self-approval prevention
  - Duplicate approval prevention
  - Rejection requires message
  - Project-based approval tracking

### 3. Leave Balance Management

#### Leave Balance Types
- **Primary Leave:** Jan-Jul (1.5 days/month)
- **Secondary Leave:** Aug-Dec (1.5 days/month)
- **Carry Forward:** From previous year
- **Comp Off:** Earned compensatory off

#### Get Leave Balance
- **Endpoint:** `GET /api/leaves/balance`
- **Access:** All authenticated users
- **Features:**
  - View balance by user, year, month
  - Shows primary, secondary, carry forward totals

#### Award Leaves
- **Endpoint:** `POST /api/leaves/award`
- **Access:** `ADMIN` only
- **Features:**
  - Admin can manually award leaves to employees
  - Creates transaction record

### 4. Leave Balance Deduction Logic
- Primary leave deducted first
- Then secondary leave
- Can borrow up to -3 days maximum
- Transaction records track all changes

---

## ⏰ Time Log Management Features

### 1. Time Log Entry

#### Create Time Log
- **Endpoint:** `POST /api/timelogs`
- **Access:** All employees
- **Features:**
  - Log time for allocated projects
  - Hours per entry: 0-3 hours
  - Date-based logging
  - Description field
  - Status: `SUBMITTED` (default)

#### Update Time Log
- **Endpoint:** `PUT /api/timelogs/{id}`
- **Access:** Employee can update own time logs
- **Features:**
  - Can edit only if status is `SUBMITTED`
  - Cannot edit approved/rejected logs

#### Delete Time Log
- **Endpoint:** `DELETE /api/timelogs/{id}`
- **Access:** Employee can delete own time logs

### 2. Time Log Approval

#### Approve/Reject Time Log
- **Endpoint:** `POST /api/timelogs/{id}/approve`
- **Access:** `MANAGER` role only
- **Features:**
  - Manager can approve/reject time logs
  - Status changes to `APPROVED` or `REJECTED`
  - Rejection requires message

#### Batch Approve/Reject
- **Endpoint:** `POST /api/timelogs/batch-approve`
- **Access:** `MANAGER` role only
- **Features:**
  - Approve/reject multiple time logs at once
  - Filter by user, project, date range
  - Useful for weekly/monthly approvals

### 3. Time Log Viewing

#### Get Time Logs
- **Endpoint:** `GET /api/timelogs`
- **Access:** All authenticated users
- **Features:**
  - Pagination support
  - Filter by user ID, project ID, date range, status
  - Employees see own logs
  - Managers see team logs
  - HR sees all logs

#### Get Time Logs by Project
- **Endpoint:** `GET /api/timelogs/project/{projectId}`
- **Access:** `MANAGER` or `HR` roles
- **Features:**
  - View all time logs for a specific project
  - Filter by date range and status

#### Get Total Hours by Date
- **Endpoint:** `GET /api/timelogs/total-hours`
- **Access:** All authenticated users
- **Features:**
  - Get total hours logged per day
  - Useful for daily hour tracking

---

## 🔄 Scheduled Jobs

### Leave Scheduler

#### 1. Monthly Leave Addition
- **Schedule:** 1st of every month at 12:00 AM
- **Function:** Adds 1.5 days to leave balance
  - Jan-Jul: Primary leave
  - Aug-Dec: Secondary leave
- **Status:** Requires user-service integration

#### 2. Auto Leave Approval
- **Schedule:** Daily at 12:00 PM
- **Function:** Auto-approves leaves if manager hasn't approved by 12 PM on leave start date
- **Conditions:**
  - Leave starts today
  - Status is `PENDING`
  - No manager approval yet
  - Leave types: `LEAVE`, `WFH`
- **Action:** Creates system approval record

#### 3. Leave Approval Reminders
- **Schedule:** Daily at 11:30 AM and 11:45 AM
- **Function:** Sends email reminders to managers for pending approvals
- **Status:** Publishes Kafka events (requires notification-service)

### Time Log Scheduler

#### Time Log Default Notifications
- **Schedule:** Every 3 days at 12:00 AM
- **Function:** Sends notifications to employees who haven't logged enough hours
- **Conditions:**
  - Checks last 3 working days
  - Only for `IN_HOUSE` projects
  - Sends to employee and manager
- **Status:** Publishes Kafka events (requires allocation-service and notification-service integration)

---

## 📊 Data Models

### Leave Entities
1. **LeaveRequest** - Main leave request entity
2. **LeaveBalance** - Tracks leave balance per user/month
3. **LeaveTransaction** - Transaction history for leave changes
4. **LeaveApproval** - Approval records (Manager/HR)

### Time Log Entities
1. **TimeLog** - Time log entries with project, date, hours

### Enums
- **LeaveType:** `LEAVE`, `WFH`, `COMP_OFF`
- **RequestStatus:** `PENDING`, `APPROVED`, `REJECTED`
- **TimeLogStatus:** `SUBMITTED`, `APPROVED`, `REJECTED`

---

## 🔌 Integration Points

### Kafka Integration
- **Producer:** Publishes events for:
  - `leave.requested` - New leave request created
  - `leave.approved` - Leave approved/rejected
  - `leave.auto.approved` - Auto-approved by system
  - `leave.reminder` - Reminder for pending approvals
  - `timelog.default.notification` - Time log notification check

### Required Service Integrations
1. **auth-service** - User authentication (JWT validation)
2. **admin-service** - User data, project data, allocations
3. **notification-service** - Email notifications (via Kafka)

---

## 🗄️ Database Schema

### Schema: `employee`
- `leave_requests` - Leave request records
- `leave_balances` - Leave balance per user/month
- `leave_transactions` - Leave transaction history
- `leave_approvals` - Approval records
- `time_logs` - Time log entries

### Database Configuration
- **URL:** `jdbc:postgresql://localhost:5432/webtrak`
- **Schema:** `employee`
- **DDL Mode:** `validate` (no auto-creation)

---

## 🚀 API Endpoints Summary

### Leave Endpoints
- `POST /api/leaves` - Create leave request
- `GET /api/leaves` - Get leave requests (with filters)
- `PUT /api/leaves/{id}` - Update leave request
- `DELETE /api/leaves/{id}` - Delete leave request
- `POST /api/leaves/{id}/approve` - Approve/reject leave
- `GET /api/leaves/balance` - Get leave balance
- `POST /api/leaves/award` - Award leaves (ADMIN only)

### Time Log Endpoints
- `POST /api/timelogs` - Create time log
- `GET /api/timelogs` - Get time logs (with filters)
- `PUT /api/timelogs/{id}` - Update time log
- `DELETE /api/timelogs/{id}` - Delete time log
- `POST /api/timelogs/{id}/approve` - Approve/reject time log
- `POST /api/timelogs/batch-approve` - Batch approve/reject
- `GET /api/timelogs/project/{projectId}` - Get logs by project
- `GET /api/timelogs/total-hours` - Get total hours by date

---

## ⚠️ Current Limitations & TODOs

1. **User ID Mapping:** Currently uses email hash as user ID (temporary)
   - **TODO:** Integrate with admin-service to get actual user IDs

2. **Allocation Integration:** WFH validation requires allocation data
   - **TODO:** Check if employee is on bench before allowing WFH

3. **Manager Finding:** Leave approval requires finding project managers
   - **TODO:** Integrate with admin-service to get project managers

4. **Monthly Leave Addition:** Requires iterating through all users
   - **TODO:** Fetch all users from admin-service and update balances

5. **Scheduled Jobs:** Some jobs are placeholders
   - **TODO:** Complete implementation with proper service integrations

6. **Database Schema:** Uses `employee` schema
   - **Note:** Should align with admin-service schema structure

---

## 🔗 Relationship with Other Services

### auth-service
- **Purpose:** Authentication & JWT token generation
- **Integration:** Validates JWT tokens, extracts user ID and roles
- **Shared:** JWT secret key

### admin-service
- **Purpose:** User management, project management, allocations
- **Integration Needed:**
  - Get user details by ID/email
  - Get project managers for leave approval
  - Check employee allocations (for WFH validation)
  - Get all users (for monthly leave addition)

### notification-service (via Kafka)
- **Purpose:** Email notifications
- **Integration:** Consumes Kafka events for sending emails

---

## 📝 Key Business Rules

### Leave Rules
1. Half-day leave only for single day
2. Cannot apply if overlapping pending/approved leave exists
3. Can borrow up to -3 days maximum
4. WFH not allowed if on bench (unless HR)
5. Two-level approval: Manager → HR
6. HR has final authority
7. Auto-approval if manager doesn't approve by 12 PM on start date

### Time Log Rules
1. Hours per entry: 0-3 hours
2. Can only edit if status is `SUBMITTED`
3. Only manager can approve/reject
4. Batch approval available for date ranges

---

## 🛠️ Technology Stack

- **Framework:** Spring Boot 3.2.0
- **Java:** 17
- **Database:** PostgreSQL
- **Security:** Spring Security + JWT
- **Messaging:** Apache Kafka
- **API Documentation:** Swagger/OpenAPI
- **ORM:** JPA/Hibernate

