-- Database Queries for Auth Service Testing
-- Connect to PostgreSQL: psql -U postgres -d webtrak

-- ============================================
-- DATABASE SETUP
-- ============================================

-- Create database (if not exists)
-- Run this as postgres superuser
-- CREATE DATABASE webtrak;

-- Connect to webtrak database
\c webtrak

-- Create auth schema (if not exists)
CREATE SCHEMA IF NOT EXISTS auth;

-- ============================================
-- CHECK SCHEMAS
-- ============================================

-- List all schemas
\dn

-- List all tables in public schema (user-service tables)
\dt public.*

-- List all tables in auth schema
\dt auth.*

-- ============================================
-- USER SERVICE TABLES (if in same database)
-- ============================================

-- Check if users table exists
SELECT table_name, table_schema
FROM information_schema.tables
WHERE table_name LIKE '%user%'
ORDER BY table_schema, table_name;

-- View users table structure (adjust schema/table name)
SELECT column_name, data_type, is_nullable
FROM information_schema.columns
WHERE table_schema = 'public' 
  AND table_name = 'users'
ORDER BY ordinal_position;

-- ============================================
-- QUERY USERS
-- ============================================

-- Get all users (adjust table name based on user-service)
SELECT 
    id,
    employee_id,
    email,
    first_name,
    last_name,
    user_type,
    status,
    created_at,
    updated_at
FROM users
ORDER BY created_at DESC;

-- Get user by email
SELECT 
    id,
    employee_id,
    email,
    first_name,
    last_name,
    user_type,
    status
FROM users
WHERE email = 'admin@webtrak.com';

-- Count users by status
SELECT 
    status,
    COUNT(*) as count
FROM users
GROUP BY status;

-- Count users by user_type
SELECT 
    user_type,
    COUNT(*) as count
FROM users
GROUP BY user_type;

-- ============================================
-- QUERY USER ROLES (if stored separately)
-- ============================================

-- Get users with their roles
SELECT 
    u.id,
    u.email,
    u.first_name,
    u.last_name,
    STRING_AGG(r.role_name, ', ') as roles
FROM users u
LEFT JOIN user_roles ur ON u.id = ur.user_id
LEFT JOIN roles r ON ur.role_id = r.id
GROUP BY u.id, u.email, u.first_name, u.last_name
ORDER BY u.email;

-- Get users with ADMIN role
SELECT 
    u.id,
    u.email,
    u.first_name,
    u.last_name
FROM users u
INNER JOIN user_roles ur ON u.id = ur.user_id
INNER JOIN roles r ON ur.role_id = r.id
WHERE r.role_name = 'ADMIN';

-- ============================================
-- VERIFY NEWLY CREATED USERS
-- ============================================

-- Check users created today
SELECT 
    id,
    employee_id,
    email,
    first_name,
    last_name,
    status,
    created_at
FROM users
WHERE DATE(created_at) = CURRENT_DATE
ORDER BY created_at DESC;

-- Verify user status is ACTIVE (for newly created users)
SELECT 
    id,
    email,
    status,
    created_at
FROM users
WHERE email LIKE 'testuser%@webtrak.com'
ORDER BY created_at DESC;

-- ============================================
-- AUTH SCHEMA TABLES (if any)
-- ============================================

-- Check auth schema tables
SELECT table_name
FROM information_schema.tables
WHERE table_schema = 'auth';

-- ============================================
-- DATABASE STATISTICS
-- ============================================

-- Total number of users
SELECT COUNT(*) as total_users FROM users;

-- Users by status
SELECT 
    status,
    COUNT(*) as count,
    ROUND(COUNT(*) * 100.0 / (SELECT COUNT(*) FROM users), 2) as percentage
FROM users
GROUP BY status;

-- Users by role (if roles table exists)
SELECT 
    r.role_name,
    COUNT(DISTINCT ur.user_id) as user_count
FROM roles r
LEFT JOIN user_roles ur ON r.id = ur.role_id
GROUP BY r.role_name
ORDER BY user_count DESC;

-- ============================================
-- CLEANUP (for testing)
-- ============================================

-- Delete test users (use with caution!)
-- DELETE FROM users WHERE email LIKE 'testuser%@webtrak.com';

-- ============================================
-- USEFUL COMMANDS
-- ============================================

-- Show current database
SELECT current_database();

-- Show current schema
SELECT current_schema();

-- Show all databases
\l

-- Show all tables in current schema
\dt

-- Describe table structure
\d users

-- Show table size
SELECT 
    pg_size_pretty(pg_total_relation_size('users')) as total_size,
    pg_size_pretty(pg_relation_size('users')) as table_size,
    pg_size_pretty(pg_indexes_size('users')) as indexes_size;

