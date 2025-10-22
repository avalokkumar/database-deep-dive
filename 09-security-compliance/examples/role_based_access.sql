-- ============================================
-- Role-Based Access Control (RBAC)
-- PostgreSQL implementation
-- ============================================

-- ============================================
-- CREATE ROLES
-- ============================================

-- Create base roles
CREATE ROLE readonly;
CREATE ROLE readwrite;
CREATE ROLE admin;

-- Create application-specific roles
CREATE ROLE app_user;
CREATE ROLE app_service;
CREATE ROLE data_analyst;
CREATE ROLE dba;

-- ============================================
-- GRANT PERMISSIONS TO ROLES
-- ============================================

-- ReadOnly role: SELECT only
GRANT CONNECT ON DATABASE mydb TO readonly;
GRANT USAGE ON SCHEMA public TO readonly;
GRANT SELECT ON ALL TABLES IN SCHEMA public TO readonly;
GRANT SELECT ON ALL SEQUENCES IN SCHEMA public TO readonly;

-- Set default privileges for future tables
ALTER DEFAULT PRIVILEGES IN SCHEMA public 
GRANT SELECT ON TABLES TO readonly;

-- ReadWrite role: SELECT, INSERT, UPDATE, DELETE
GRANT CONNECT ON DATABASE mydb TO readwrite;
GRANT USAGE ON SCHEMA public TO readwrite;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO readwrite;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO readwrite;

ALTER DEFAULT PRIVILEGES IN SCHEMA public 
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO readwrite;

ALTER DEFAULT PRIVILEGES IN SCHEMA public 
GRANT USAGE, SELECT ON SEQUENCES TO readwrite;

-- Admin role: All privileges
GRANT CONNECT ON DATABASE mydb TO admin;
GRANT ALL PRIVILEGES ON DATABASE mydb TO admin;
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO admin;
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO admin;
GRANT ALL PRIVILEGES ON SCHEMA public TO admin;

-- ============================================
-- CREATE USERS AND ASSIGN ROLES
-- ============================================

-- Create users
CREATE USER alice WITH PASSWORD 'secure_password_1';
CREATE USER bob WITH PASSWORD 'secure_password_2';
CREATE USER carol WITH PASSWORD 'secure_password_3';
CREATE USER dave WITH PASSWORD 'secure_password_4';

-- Assign roles to users
GRANT readonly TO alice;
GRANT readwrite TO bob;
GRANT admin TO carol;
GRANT data_analyst TO dave;

-- ============================================
-- ROLE INHERITANCE
-- ============================================

-- Create role hierarchy
CREATE ROLE employee;
CREATE ROLE manager;
CREATE ROLE executive;

-- Grant base permissions to employee
GRANT CONNECT ON DATABASE mydb TO employee;
GRANT USAGE ON SCHEMA public TO employee;
GRANT SELECT ON ALL TABLES IN SCHEMA public TO employee;

-- Manager inherits employee permissions plus more
GRANT employee TO manager;
GRANT INSERT, UPDATE ON ALL TABLES IN SCHEMA public TO manager;

-- Executive inherits manager permissions plus more
GRANT manager TO executive;
GRANT DELETE ON ALL TABLES IN SCHEMA public TO executive;

-- ============================================
-- TABLE-LEVEL PERMISSIONS
-- ============================================

-- Create sample tables
CREATE TABLE employees (
    employee_id SERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) UNIQUE NOT NULL,
    salary DECIMAL(10, 2),
    department VARCHAR(100)
);

CREATE TABLE departments (
    department_id SERIAL PRIMARY KEY,
    department_name VARCHAR(100) NOT NULL,
    budget DECIMAL(12, 2)
);

-- Grant specific table permissions
GRANT SELECT ON employees TO data_analyst;
GRANT SELECT, INSERT, UPDATE ON employees TO manager;
GRANT ALL PRIVILEGES ON employees TO admin;

-- Revoke specific permissions
REVOKE SELECT ON employees FROM readonly;
GRANT SELECT (employee_id, name, email, department) ON employees TO readonly;
-- Note: salary column is hidden from readonly role

-- ============================================
-- COLUMN-LEVEL PERMISSIONS
-- ============================================

-- Grant access to specific columns only
GRANT SELECT (employee_id, name, department) ON employees TO data_analyst;

-- Allow updates to specific columns
GRANT UPDATE (email, department) ON employees TO app_user;

-- ============================================
-- ROW-LEVEL SECURITY (RLS)
-- ============================================

-- Enable RLS on table
ALTER TABLE employees ENABLE ROW LEVEL SECURITY;

-- Create policy: users can only see their own department
CREATE POLICY employee_department_policy ON employees
    FOR SELECT
    USING (department = current_setting('app.current_department', true));

-- Create policy: managers can see all in their department
CREATE POLICY manager_department_policy ON employees
    FOR ALL
    TO manager
    USING (department = current_setting('app.current_department', true));

-- Create policy: admins can see everything
CREATE POLICY admin_all_policy ON employees
    FOR ALL
    TO admin
    USING (true);

-- Set department for current session
SET app.current_department = 'Engineering';

-- Now queries will be filtered by department
SELECT * FROM employees; -- Only shows Engineering employees

-- ============================================
-- FUNCTION-LEVEL PERMISSIONS
-- ============================================

-- Create function
CREATE OR REPLACE FUNCTION get_employee_count()
RETURNS INTEGER AS $$
BEGIN
    RETURN (SELECT COUNT(*) FROM employees);
END;
$$ LANGUAGE plpgsql SECURITY DEFINER;

-- Grant execute permission
GRANT EXECUTE ON FUNCTION get_employee_count() TO readonly;

-- Revoke execute permission
REVOKE EXECUTE ON FUNCTION get_employee_count() FROM PUBLIC;

-- ============================================
-- SCHEMA-LEVEL PERMISSIONS
-- ============================================

-- Create separate schemas for different purposes
CREATE SCHEMA hr;
CREATE SCHEMA finance;
CREATE SCHEMA analytics;

-- Grant schema access
GRANT USAGE ON SCHEMA hr TO manager;
GRANT USAGE ON SCHEMA finance TO executive;
GRANT USAGE ON SCHEMA analytics TO data_analyst;

-- Grant permissions on all tables in schema
GRANT SELECT ON ALL TABLES IN SCHEMA analytics TO data_analyst;

-- ============================================
-- TEMPORARY PERMISSIONS
-- ============================================

-- Grant temporary elevated permissions
GRANT admin TO bob;

-- User performs administrative task
-- ...

-- Revoke elevated permissions
REVOKE admin FROM bob;

-- ============================================
-- AUDIT ROLE PERMISSIONS
-- ============================================

-- View role memberships
SELECT 
    r.rolname as role,
    m.rolname as member
FROM pg_roles r
JOIN pg_auth_members am ON r.oid = am.roleid
JOIN pg_roles m ON am.member = m.oid
ORDER BY r.rolname, m.rolname;

-- View table permissions
SELECT 
    grantee,
    table_schema,
    table_name,
    privilege_type
FROM information_schema.table_privileges
WHERE table_schema = 'public'
ORDER BY table_name, grantee;

-- View column permissions
SELECT 
    grantee,
    table_schema,
    table_name,
    column_name,
    privilege_type
FROM information_schema.column_privileges
WHERE table_schema = 'public'
ORDER BY table_name, column_name, grantee;

-- View role attributes
SELECT 
    rolname,
    rolsuper,
    rolinherit,
    rolcreaterole,
    rolcreatedb,
    rolcanlogin,
    rolconnlimit,
    rolvaliduntil
FROM pg_roles
WHERE rolname NOT LIKE 'pg_%'
ORDER BY rolname;

-- ============================================
-- SECURITY BEST PRACTICES
-- ============================================

-- 1. Principle of Least Privilege
-- Grant only necessary permissions
GRANT SELECT ON specific_table TO specific_user;

-- 2. Use roles instead of granting to individual users
GRANT role_name TO user_name;

-- 3. Regularly audit permissions
SELECT * FROM information_schema.table_privileges 
WHERE grantee = 'username';

-- 4. Revoke PUBLIC permissions
REVOKE ALL ON DATABASE mydb FROM PUBLIC;
REVOKE ALL ON SCHEMA public FROM PUBLIC;

-- 5. Use strong passwords
ALTER USER alice WITH PASSWORD 'StrongP@ssw0rd!2024';

-- 6. Set connection limits
ALTER USER app_user CONNECTION LIMIT 10;

-- 7. Set password expiration
ALTER USER alice VALID UNTIL '2025-12-31';

-- ============================================
-- ROLE MANAGEMENT FUNCTIONS
-- ============================================

-- Create function to grant standard permissions
CREATE OR REPLACE FUNCTION grant_readonly_access(username TEXT)
RETURNS VOID AS $$
BEGIN
    EXECUTE format('GRANT readonly TO %I', username);
    RAISE NOTICE 'Granted readonly access to %', username;
END;
$$ LANGUAGE plpgsql;

-- Create function to revoke all permissions
CREATE OR REPLACE FUNCTION revoke_all_access(username TEXT)
RETURNS VOID AS $$
BEGIN
    EXECUTE format('REVOKE ALL PRIVILEGES ON ALL TABLES IN SCHEMA public FROM %I', username);
    EXECUTE format('REVOKE ALL PRIVILEGES ON DATABASE mydb FROM %I', username);
    RAISE NOTICE 'Revoked all access from %', username;
END;
$$ LANGUAGE plpgsql;

-- ============================================
-- MONITORING AND ALERTS
-- ============================================

-- Create table to log permission changes
CREATE TABLE permission_audit (
    audit_id SERIAL PRIMARY KEY,
    username TEXT,
    action TEXT,
    object_type TEXT,
    object_name TEXT,
    granted_by TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Create trigger to log permission changes
CREATE OR REPLACE FUNCTION log_permission_change()
RETURNS event_trigger AS $$
BEGIN
    INSERT INTO permission_audit (username, action, granted_by)
    VALUES (current_user, TG_TAG, session_user);
END;
$$ LANGUAGE plpgsql;

-- Create event trigger
CREATE EVENT TRIGGER log_grants
ON ddl_command_end
WHEN TAG IN ('GRANT', 'REVOKE')
EXECUTE FUNCTION log_permission_change();

-- ============================================
-- CLEANUP
-- ============================================

/*
-- Drop roles
DROP ROLE IF EXISTS readonly;
DROP ROLE IF EXISTS readwrite;
DROP ROLE IF EXISTS admin;
DROP ROLE IF EXISTS app_user;
DROP ROLE IF EXISTS data_analyst;
DROP ROLE IF EXISTS employee;
DROP ROLE IF EXISTS manager;
DROP ROLE IF EXISTS executive;

-- Drop users
DROP USER IF EXISTS alice;
DROP USER IF EXISTS bob;
DROP USER IF EXISTS carol;
DROP USER IF EXISTS dave;

-- Drop tables
DROP TABLE IF EXISTS employees CASCADE;
DROP TABLE IF EXISTS departments CASCADE;
DROP TABLE IF EXISTS permission_audit CASCADE;
*/
