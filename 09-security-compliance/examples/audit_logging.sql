-- ============================================
-- Comprehensive Audit Logging System
-- PostgreSQL implementation
-- ============================================

-- ============================================
-- CREATE AUDIT TABLES
-- ============================================

-- Main audit log table
CREATE TABLE audit_log (
    audit_id BIGSERIAL PRIMARY KEY,
    table_name VARCHAR(100) NOT NULL,
    operation VARCHAR(10) NOT NULL,
    user_name VARCHAR(100) NOT NULL,
    client_addr INET,
    application_name VARCHAR(100),
    old_data JSONB,
    new_data JSONB,
    changed_fields TEXT[],
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Login/logout audit
CREATE TABLE login_audit (
    login_id BIGSERIAL PRIMARY KEY,
    user_name VARCHAR(100) NOT NULL,
    login_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    logout_time TIMESTAMP,
    client_addr INET,
    success BOOLEAN,
    failure_reason TEXT
);

-- Schema change audit
CREATE TABLE schema_audit (
    schema_audit_id BIGSERIAL PRIMARY KEY,
    command_tag VARCHAR(100),
    object_type VARCHAR(100),
    object_name VARCHAR(255),
    command TEXT,
    user_name VARCHAR(100),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Permission change audit
CREATE TABLE permission_audit (
    permission_audit_id BIGSERIAL PRIMARY KEY,
    action VARCHAR(50),
    object_type VARCHAR(100),
    object_name VARCHAR(255),
    grantee VARCHAR(100),
    grantor VARCHAR(100),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Create indexes for performance
CREATE INDEX idx_audit_log_table ON audit_log(table_name);
CREATE INDEX idx_audit_log_operation ON audit_log(operation);
CREATE INDEX idx_audit_log_user ON audit_log(user_name);
CREATE INDEX idx_audit_log_created ON audit_log(created_at);
CREATE INDEX idx_login_audit_user ON login_audit(user_name);
CREATE INDEX idx_login_audit_time ON login_audit(login_time);

-- ============================================
-- AUDIT TRIGGER FUNCTION
-- ============================================

CREATE OR REPLACE FUNCTION audit_trigger_func()
RETURNS TRIGGER AS $$
DECLARE
    old_data JSONB;
    new_data JSONB;
    changed_fields TEXT[];
BEGIN
    -- Capture old and new data
    IF (TG_OP = 'DELETE') THEN
        old_data = to_jsonb(OLD);
        new_data = NULL;
    ELSIF (TG_OP = 'UPDATE') THEN
        old_data = to_jsonb(OLD);
        new_data = to_jsonb(NEW);
        
        -- Identify changed fields
        SELECT array_agg(key)
        INTO changed_fields
        FROM jsonb_each(old_data)
        WHERE old_data->key IS DISTINCT FROM new_data->key;
    ELSIF (TG_OP = 'INSERT') THEN
        old_data = NULL;
        new_data = to_jsonb(NEW);
    END IF;
    
    -- Insert audit record
    INSERT INTO audit_log (
        table_name,
        operation,
        user_name,
        client_addr,
        application_name,
        old_data,
        new_data,
        changed_fields
    ) VALUES (
        TG_TABLE_NAME,
        TG_OP,
        session_user,
        inet_client_addr(),
        current_setting('application_name', true),
        old_data,
        new_data,
        changed_fields
    );
    
    -- Return appropriate value
    IF (TG_OP = 'DELETE') THEN
        RETURN OLD;
    ELSE
        RETURN NEW;
    END IF;
END;
$$ LANGUAGE plpgsql;

-- ============================================
-- APPLY AUDIT TRIGGERS TO TABLES
-- ============================================

-- Create sample tables to audit
CREATE TABLE users (
    user_id SERIAL PRIMARY KEY,
    username VARCHAR(255) NOT NULL,
    email VARCHAR(255) UNIQUE NOT NULL,
    status VARCHAR(50) DEFAULT 'active',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE orders (
    order_id SERIAL PRIMARY KEY,
    user_id INTEGER REFERENCES users(user_id),
    total_amount DECIMAL(10, 2),
    status VARCHAR(50),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Apply audit triggers
CREATE TRIGGER users_audit_trigger
    AFTER INSERT OR UPDATE OR DELETE ON users
    FOR EACH ROW EXECUTE FUNCTION audit_trigger_func();

CREATE TRIGGER orders_audit_trigger
    AFTER INSERT OR UPDATE OR DELETE ON orders
    FOR EACH ROW EXECUTE FUNCTION audit_trigger_func();

-- ============================================
-- TEST AUDIT LOGGING
-- ============================================

-- Insert (will be audited)
INSERT INTO users (username, email) VALUES ('alice', 'alice@example.com');

-- Update (will be audited)
UPDATE users SET status = 'inactive' WHERE username = 'alice';

-- Delete (will be audited)
DELETE FROM users WHERE username = 'alice';

-- View audit log
SELECT 
    audit_id,
    table_name,
    operation,
    user_name,
    changed_fields,
    created_at
FROM audit_log
ORDER BY created_at DESC
LIMIT 10;

-- ============================================
-- LOGIN/LOGOUT TRACKING
-- ============================================

-- Function to log login
CREATE OR REPLACE FUNCTION log_login(
    p_username VARCHAR,
    p_success BOOLEAN,
    p_failure_reason TEXT DEFAULT NULL
) RETURNS INTEGER AS $$
DECLARE
    v_login_id INTEGER;
BEGIN
    INSERT INTO login_audit (user_name, client_addr, success, failure_reason)
    VALUES (p_username, inet_client_addr(), p_success, p_failure_reason)
    RETURNING login_id INTO v_login_id;
    
    RETURN v_login_id;
END;
$$ LANGUAGE plpgsql;

-- Function to log logout
CREATE OR REPLACE FUNCTION log_logout(p_username VARCHAR)
RETURNS VOID AS $$
BEGIN
    UPDATE login_audit
    SET logout_time = CURRENT_TIMESTAMP
    WHERE user_name = p_username
      AND logout_time IS NULL
    ORDER BY login_time DESC
    LIMIT 1;
END;
$$ LANGUAGE plpgsql;

-- Test login/logout logging
SELECT log_login('alice', true);
SELECT log_logout('alice');

-- ============================================
-- SCHEMA CHANGE TRACKING
-- ============================================

-- Event trigger function for DDL commands
CREATE OR REPLACE FUNCTION log_ddl_command()
RETURNS event_trigger AS $$
DECLARE
    obj RECORD;
BEGIN
    FOR obj IN SELECT * FROM pg_event_trigger_ddl_commands()
    LOOP
        INSERT INTO schema_audit (
            command_tag,
            object_type,
            object_name,
            command,
            user_name
        ) VALUES (
            TG_TAG,
            obj.object_type,
            obj.object_identity,
            current_query(),
            session_user
        );
    END LOOP;
END;
$$ LANGUAGE plpgsql;

-- Create event trigger
CREATE EVENT TRIGGER log_ddl_events
ON ddl_command_end
EXECUTE FUNCTION log_ddl_command();

-- Test: Create a table (will be logged)
CREATE TABLE test_table (id INTEGER);

-- View schema changes
SELECT * FROM schema_audit ORDER BY created_at DESC LIMIT 5;

-- ============================================
-- PERMISSION CHANGE TRACKING
-- ============================================

-- Event trigger for GRANT/REVOKE
CREATE OR REPLACE FUNCTION log_permission_change()
RETURNS event_trigger AS $$
BEGIN
    INSERT INTO permission_audit (
        action,
        object_type,
        object_name,
        grantor
    ) VALUES (
        TG_TAG,
        'UNKNOWN',
        'UNKNOWN',
        session_user
    );
END;
$$ LANGUAGE plpgsql;

CREATE EVENT TRIGGER log_grant_revoke
ON ddl_command_end
WHEN TAG IN ('GRANT', 'REVOKE')
EXECUTE FUNCTION log_permission_change();

-- ============================================
-- AUDIT QUERIES AND REPORTS
-- ============================================

-- Query 1: Recent changes by user
SELECT 
    user_name,
    table_name,
    operation,
    COUNT(*) as change_count
FROM audit_log
WHERE created_at > CURRENT_DATE - INTERVAL '7 days'
GROUP BY user_name, table_name, operation
ORDER BY change_count DESC;

-- Query 2: Failed login attempts
SELECT 
    user_name,
    COUNT(*) as failed_attempts,
    MAX(login_time) as last_attempt
FROM login_audit
WHERE success = false
  AND login_time > CURRENT_DATE - INTERVAL '1 day'
GROUP BY user_name
HAVING COUNT(*) > 3
ORDER BY failed_attempts DESC;

-- Query 3: Data changes for specific record
SELECT 
    operation,
    user_name,
    old_data,
    new_data,
    changed_fields,
    created_at
FROM audit_log
WHERE table_name = 'users'
  AND (old_data->>'user_id' = '1' OR new_data->>'user_id' = '1')
ORDER BY created_at DESC;

-- Query 4: Schema changes
SELECT 
    command_tag,
    object_type,
    object_name,
    user_name,
    created_at
FROM schema_audit
ORDER BY created_at DESC
LIMIT 20;

-- Query 5: User activity summary
SELECT 
    user_name,
    COUNT(DISTINCT table_name) as tables_accessed,
    COUNT(*) as total_operations,
    SUM(CASE WHEN operation = 'INSERT' THEN 1 ELSE 0 END) as inserts,
    SUM(CASE WHEN operation = 'UPDATE' THEN 1 ELSE 0 END) as updates,
    SUM(CASE WHEN operation = 'DELETE' THEN 1 ELSE 0 END) as deletes,
    MIN(created_at) as first_activity,
    MAX(created_at) as last_activity
FROM audit_log
WHERE created_at > CURRENT_DATE - INTERVAL '30 days'
GROUP BY user_name
ORDER BY total_operations DESC;

-- ============================================
-- AUDIT LOG RETENTION AND ARCHIVAL
-- ============================================

-- Create archive table
CREATE TABLE audit_log_archive (
    LIKE audit_log INCLUDING ALL
);

-- Function to archive old audit logs
CREATE OR REPLACE FUNCTION archive_old_audit_logs(days_to_keep INTEGER)
RETURNS INTEGER AS $$
DECLARE
    rows_archived INTEGER;
BEGIN
    -- Move old records to archive
    WITH moved_rows AS (
        DELETE FROM audit_log
        WHERE created_at < CURRENT_DATE - days_to_keep * INTERVAL '1 day'
        RETURNING *
    )
    INSERT INTO audit_log_archive
    SELECT * FROM moved_rows;
    
    GET DIAGNOSTICS rows_archived = ROW_COUNT;
    
    RETURN rows_archived;
END;
$$ LANGUAGE plpgsql;

-- Archive logs older than 90 days
SELECT archive_old_audit_logs(90);

-- ============================================
-- AUDIT LOG ANALYSIS VIEWS
-- ============================================

-- View: Recent suspicious activity
CREATE OR REPLACE VIEW suspicious_activity AS
SELECT 
    user_name,
    table_name,
    operation,
    COUNT(*) as operation_count,
    MAX(created_at) as last_occurrence
FROM audit_log
WHERE created_at > CURRENT_TIMESTAMP - INTERVAL '1 hour'
GROUP BY user_name, table_name, operation
HAVING COUNT(*) > 100;  -- More than 100 operations in an hour

-- View: Data access patterns
CREATE OR REPLACE VIEW data_access_patterns AS
SELECT 
    table_name,
    operation,
    COUNT(*) as access_count,
    COUNT(DISTINCT user_name) as unique_users,
    MIN(created_at) as first_access,
    MAX(created_at) as last_access
FROM audit_log
WHERE created_at > CURRENT_DATE - INTERVAL '7 days'
GROUP BY table_name, operation;

-- ============================================
-- COMPLIANCE REPORTS
-- ============================================

-- GDPR: Data access report for specific user
CREATE OR REPLACE FUNCTION gdpr_data_access_report(p_user_email VARCHAR)
RETURNS TABLE (
    access_time TIMESTAMP,
    accessed_by VARCHAR,
    operation VARCHAR,
    data_accessed JSONB
) AS $$
BEGIN
    RETURN QUERY
    SELECT 
        al.created_at,
        al.user_name,
        al.operation,
        COALESCE(al.new_data, al.old_data)
    FROM audit_log al
    WHERE (al.old_data->>'email' = p_user_email OR al.new_data->>'email' = p_user_email)
    ORDER BY al.created_at DESC;
END;
$$ LANGUAGE plpgsql;

-- Generate report
SELECT * FROM gdpr_data_access_report('alice@example.com');

-- ============================================
-- CLEANUP
-- ============================================

/*
DROP TABLE IF EXISTS audit_log CASCADE;
DROP TABLE IF EXISTS login_audit CASCADE;
DROP TABLE IF EXISTS schema_audit CASCADE;
DROP TABLE IF EXISTS permission_audit CASCADE;
DROP TABLE IF EXISTS audit_log_archive CASCADE;
DROP TABLE IF EXISTS users CASCADE;
DROP TABLE IF EXISTS orders CASCADE;
DROP TABLE IF EXISTS test_table CASCADE;
DROP FUNCTION IF EXISTS audit_trigger_func CASCADE;
DROP FUNCTION IF EXISTS log_login CASCADE;
DROP FUNCTION IF EXISTS log_logout CASCADE;
DROP FUNCTION IF EXISTS log_ddl_command CASCADE;
DROP FUNCTION IF EXISTS log_permission_change CASCADE;
DROP FUNCTION IF EXISTS archive_old_audit_logs CASCADE;
DROP FUNCTION IF EXISTS gdpr_data_access_report CASCADE;
DROP EVENT TRIGGER IF EXISTS log_ddl_events;
DROP EVENT TRIGGER IF EXISTS log_grant_revoke;
*/
