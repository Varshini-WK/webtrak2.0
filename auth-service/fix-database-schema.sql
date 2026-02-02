-- Fix Database Schema for Auth Service
-- Run this SQL script to fix the users table structure

-- Connect to database first:
-- psql -U postgres -d webtrak

-- Step 1: Drop existing tables if they exist (WARNING: This will delete all data!)
DROP TABLE IF EXISTS public.user_roles CASCADE;
DROP TABLE IF EXISTS public.users CASCADE;
DROP TABLE IF EXISTS public.roles CASCADE;

-- Step 2: Create roles table
CREATE TABLE IF NOT EXISTS public.roles (
    id BIGSERIAL PRIMARY KEY,
    role_name VARCHAR(50) UNIQUE NOT NULL
);

-- Step 3: Create users table with role_id
CREATE TABLE IF NOT EXISTS public.users (
    id BIGSERIAL PRIMARY KEY,
    employee_id VARCHAR(50) UNIQUE NOT NULL,
    email VARCHAR(255) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    user_type VARCHAR(20),
    status VARCHAR(20),
    phone VARCHAR(20),
    department VARCHAR(100),
    designation VARCHAR(100),
    profile_picture_url VARCHAR(500),
    role_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP,
    CONSTRAINT fk_user_role FOREIGN KEY (role_id) REFERENCES public.roles(id)
);

-- Step 4: Create indexes for better performance
CREATE INDEX IF NOT EXISTS idx_users_email ON public.users(email);
CREATE INDEX IF NOT EXISTS idx_users_employee_id ON public.users(employee_id);
CREATE INDEX IF NOT EXISTS idx_users_role_id ON public.users(role_id);

-- Step 5: Insert default roles
INSERT INTO public.roles (role_name) VALUES ('ADMIN'), ('HR'), ('EMPLOYEE'), ('MANAGER')
ON CONFLICT (role_name) DO NOTHING;

-- Verify tables created
SELECT table_name FROM information_schema.tables 
WHERE table_schema = 'public' 
AND table_name IN ('users', 'roles')
ORDER BY table_name;

