-- ============================================
-- Row-Level Security (RLS) Examples
-- PostgreSQL fine-grained access control
-- ============================================

-- ============================================
-- BASIC RLS SETUP
-- ============================================

-- Create sample table
DROP TABLE IF EXISTS documents CASCADE;

CREATE TABLE documents (
    document_id SERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    content TEXT,
    owner_id INTEGER NOT NULL,
    department VARCHAR(100),
    classification VARCHAR(50),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Insert sample data
INSERT INTO documents (title, content, owner_id, department, classification) VALUES
    ('Q1 Report', 'Quarterly financial report', 1, 'Finance', 'confidential'),
    ('Team Meeting Notes', 'Weekly team sync notes', 2, 'Engineering', 'internal'),
    ('Product Roadmap', 'Product development plan', 1, 'Product', 'confidential'),
    ('Public Announcement', 'Company news', 3, 'Marketing', 'public'),
    ('HR Policy', 'Employee handbook', 4, 'HR', 'internal');

-- Enable RLS on the table
ALTER TABLE documents ENABLE ROW LEVEL SECURITY;

-- ============================================
-- POLICY 1: Users can only see their own documents
-- ============================================

CREATE POLICY user_own_documents ON documents
    FOR ALL
    USING (owner_id = current_setting('app.current_user_id')::INTEGER);

-- Set current user context
SET app.current_user_id = '1';

-- Query will only return documents owned by user 1
SELECT * FROM documents;

-- ============================================
-- POLICY 2: Department-based access
-- ============================================

CREATE POLICY department_access ON documents
    FOR SELECT
    USING (department = current_setting('app.current_department', true));

-- Set department context
SET app.current_department = 'Engineering';

-- Query will only return Engineering documents
SELECT * FROM documents;

-- ============================================
-- POLICY 3: Classification-based access
-- ============================================

-- Create user roles
CREATE ROLE public_user;
CREATE ROLE internal_user;
CREATE ROLE confidential_user;

-- Policy for public users
CREATE POLICY public_access ON documents
    FOR SELECT
    TO public_user
    USING (classification = 'public');

-- Policy for internal users
CREATE POLICY internal_access ON documents
    FOR SELECT
    TO internal_user
    USING (classification IN ('public', 'internal'));

-- Policy for confidential users
CREATE POLICY confidential_access ON documents
    FOR SELECT
    TO confidential_user
    USING (classification IN ('public', 'internal', 'confidential'));

-- ============================================
-- POLICY 4: Multi-tenant isolation
-- ============================================

DROP TABLE IF EXISTS tenant_data CASCADE;

CREATE TABLE tenant_data (
    id SERIAL PRIMARY KEY,
    tenant_id INTEGER NOT NULL,
    data TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Enable RLS
ALTER TABLE tenant_data ENABLE ROW LEVEL SECURITY;

-- Policy: Users can only access their tenant's data
CREATE POLICY tenant_isolation ON tenant_data
    FOR ALL
    USING (tenant_id = current_setting('app.tenant_id')::INTEGER);

-- Insert sample data
INSERT INTO tenant_data (tenant_id, data) VALUES
    (1, 'Tenant 1 data'),
    (2, 'Tenant 2 data'),
    (3, 'Tenant 3 data');

-- Set tenant context
SET app.tenant_id = '1';

-- Only sees tenant 1 data
SELECT * FROM tenant_data;

-- ============================================
-- POLICY 5: Time-based access
-- ============================================

DROP TABLE IF EXISTS scheduled_content CASCADE;

CREATE TABLE scheduled_content (
    id SERIAL PRIMARY KEY,
    title VARCHAR(255),
    content TEXT,
    publish_date TIMESTAMP,
    expire_date TIMESTAMP
);

ALTER TABLE scheduled_content ENABLE ROW LEVEL SECURITY;

-- Policy: Only show content within valid date range
CREATE POLICY time_based_access ON scheduled_content
    FOR SELECT
    USING (
        publish_date <= CURRENT_TIMESTAMP 
        AND (expire_date IS NULL OR expire_date > CURRENT_TIMESTAMP)
    );

-- Insert sample data
INSERT INTO scheduled_content (title, content, publish_date, expire_date) VALUES
    ('Past Content', 'Old content', '2023-01-01', '2023-12-31'),
    ('Current Content', 'Active content', '2024-01-01', '2025-12-31'),
    ('Future Content', 'Upcoming content', '2025-01-01', NULL);

-- Only shows current content
SELECT * FROM scheduled_content;

-- ============================================
-- POLICY 6: Hierarchical access (Manager can see team data)
-- ============================================

DROP TABLE IF EXISTS employee_records CASCADE;

CREATE TABLE employee_records (
    employee_id SERIAL PRIMARY KEY,
    name VARCHAR(255),
    manager_id INTEGER,
    salary DECIMAL(10, 2),
    performance_review TEXT
);

ALTER TABLE employee_records ENABLE ROW LEVEL SECURITY;

-- Policy: Employees can see their own records
CREATE POLICY employee_own_record ON employee_records
    FOR SELECT
    USING (employee_id = current_setting('app.current_employee_id')::INTEGER);

-- Policy: Managers can see their direct reports
CREATE POLICY manager_team_access ON employee_records
    FOR SELECT
    USING (manager_id = current_setting('app.current_employee_id')::INTEGER);

-- Insert sample data
INSERT INTO employee_records (employee_id, name, manager_id, salary, performance_review) VALUES
    (1, 'Alice (Manager)', NULL, 120000, 'Excellent'),
    (2, 'Bob', 1, 80000, 'Good'),
    (3, 'Carol', 1, 85000, 'Excellent'),
    (4, 'Dave', 2, 70000, 'Good');

-- Set context as manager (Alice)
SET app.current_employee_id = '1';

-- Alice sees her own record + her direct reports (Bob, Carol)
SELECT * FROM employee_records;

-- ============================================
-- POLICY 7: Combining multiple conditions
-- ============================================

DROP TABLE IF EXISTS projects CASCADE;

CREATE TABLE projects (
    project_id SERIAL PRIMARY KEY,
    project_name VARCHAR(255),
    owner_id INTEGER,
    team_id INTEGER,
    status VARCHAR(50),
    is_public BOOLEAN DEFAULT false
);

ALTER TABLE projects ENABLE ROW LEVEL SECURITY;

-- Complex policy with multiple conditions
CREATE POLICY project_access ON projects
    FOR SELECT
    USING (
        is_public = true  -- Public projects
        OR owner_id = current_setting('app.current_user_id')::INTEGER  -- Owner
        OR team_id = current_setting('app.current_team_id')::INTEGER  -- Team member
        OR current_setting('app.is_admin')::BOOLEAN = true  -- Admin
    );

-- ============================================
-- POLICY 8: Different policies for different operations
-- ============================================

-- Policy for SELECT
CREATE POLICY select_policy ON documents
    FOR SELECT
    USING (
        owner_id = current_setting('app.current_user_id')::INTEGER
        OR department = current_setting('app.current_department', true)
    );

-- Policy for INSERT
CREATE POLICY insert_policy ON documents
    FOR INSERT
    WITH CHECK (owner_id = current_setting('app.current_user_id')::INTEGER);

-- Policy for UPDATE
CREATE POLICY update_policy ON documents
    FOR UPDATE
    USING (owner_id = current_setting('app.current_user_id')::INTEGER)
    WITH CHECK (owner_id = current_setting('app.current_user_id')::INTEGER);

-- Policy for DELETE
CREATE POLICY delete_policy ON documents
    FOR DELETE
    USING (
        owner_id = current_setting('app.current_user_id')::INTEGER
        OR current_setting('app.is_admin')::BOOLEAN = true
    );

-- ============================================
-- BYPASS RLS FOR SPECIFIC ROLES
-- ============================================

-- Create admin role that bypasses RLS
CREATE ROLE admin_role BYPASSRLS;

-- Or grant BYPASSRLS to existing role
ALTER ROLE admin_role BYPASSRLS;

-- Revoke BYPASSRLS
ALTER ROLE admin_role NOBYPASSRLS;

-- ============================================
-- MONITORING RLS POLICIES
-- ============================================

-- View all RLS policies
SELECT 
    schemaname,
    tablename,
    policyname,
    permissive,
    roles,
    cmd,
    qual,
    with_check
FROM pg_policies
ORDER BY tablename, policyname;

-- Check if RLS is enabled on a table
SELECT 
    schemaname,
    tablename,
    rowsecurity
FROM pg_tables
WHERE schemaname = 'public'
ORDER BY tablename;

-- ============================================
-- TESTING RLS POLICIES
-- ============================================

-- Create test users
CREATE USER test_user1 WITH PASSWORD 'password1';
CREATE USER test_user2 WITH PASSWORD 'password2';

-- Grant necessary permissions
GRANT CONNECT ON DATABASE mydb TO test_user1, test_user2;
GRANT USAGE ON SCHEMA public TO test_user1, test_user2;
GRANT SELECT ON documents TO test_user1, test_user2;

-- Test as user1
SET ROLE test_user1;
SET app.current_user_id = '1';
SELECT * FROM documents;  -- Should see user 1's documents

-- Test as user2
SET ROLE test_user2;
SET app.current_user_id = '2';
SELECT * FROM documents;  -- Should see user 2's documents

-- Reset to superuser
RESET ROLE;

-- ============================================
-- PERFORMANCE CONSIDERATIONS
-- ============================================

-- Create index on RLS filter columns
CREATE INDEX idx_documents_owner ON documents(owner_id);
CREATE INDEX idx_documents_department ON documents(department);
CREATE INDEX idx_tenant_data_tenant ON tenant_data(tenant_id);

-- Analyze query performance with RLS
EXPLAIN ANALYZE
SELECT * FROM documents
WHERE owner_id = current_setting('app.current_user_id')::INTEGER;

-- ============================================
-- DISABLE/ENABLE RLS
-- ============================================

-- Disable RLS on table
ALTER TABLE documents DISABLE ROW LEVEL SECURITY;

-- Re-enable RLS
ALTER TABLE documents ENABLE ROW LEVEL SECURITY;

-- Force RLS even for table owner
ALTER TABLE documents FORCE ROW LEVEL SECURITY;

-- ============================================
-- DROP POLICIES
-- ============================================

-- Drop specific policy
DROP POLICY IF EXISTS user_own_documents ON documents;

-- Drop all policies on a table
DO $$
DECLARE
    pol RECORD;
BEGIN
    FOR pol IN 
        SELECT policyname 
        FROM pg_policies 
        WHERE tablename = 'documents'
    LOOP
        EXECUTE format('DROP POLICY IF EXISTS %I ON documents', pol.policyname);
    END LOOP;
END $$;

-- ============================================
-- BEST PRACTICES
-- ============================================

/*
1. Set context at application level:
   - Use connection pooling with session variables
   - Set app.current_user_id on connection

2. Index RLS filter columns:
   - Create indexes on columns used in USING clause
   - Monitor query performance

3. Test policies thoroughly:
   - Test with different user contexts
   - Verify data isolation

4. Use permissive policies by default:
   - Restrictive policies (RESTRICTIVE) are ANDed
   - Permissive policies (PERMISSIVE) are ORed

5. Document policies:
   - Comment policies with business logic
   - Maintain policy documentation

6. Monitor performance:
   - RLS adds overhead to queries
   - Use EXPLAIN ANALYZE to check performance
*/

-- ============================================
-- CLEANUP
-- ============================================

/*
DROP TABLE IF EXISTS documents CASCADE;
DROP TABLE IF EXISTS tenant_data CASCADE;
DROP TABLE IF EXISTS scheduled_content CASCADE;
DROP TABLE IF EXISTS employee_records CASCADE;
DROP TABLE IF EXISTS projects CASCADE;
DROP USER IF EXISTS test_user1;
DROP USER IF EXISTS test_user2;
DROP ROLE IF EXISTS public_user;
DROP ROLE IF EXISTS internal_user;
DROP ROLE IF EXISTS confidential_user;
DROP ROLE IF EXISTS admin_role;
*/
