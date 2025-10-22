-- ============================================
-- Backup Types Examples
-- PostgreSQL backup commands and strategies
-- ============================================

-- ============================================
-- FULL BACKUP
-- ============================================

-- Method 1: pg_dump (Logical Backup)
-- Backup single database
-- pg_dump dbname > /backups/dbname_full_backup.sql

-- Backup with custom format (compressed)
-- pg_dump -Fc dbname > /backups/dbname_full_backup.dump

-- Backup all databases
-- pg_dumpall > /backups/all_databases_backup.sql

-- Backup specific tables
-- pg_dump -t users -t orders dbname > /backups/specific_tables.sql

-- Backup with verbose output
-- pg_dump -v -Fc dbname > /backups/dbname_verbose.dump

-- Method 2: pg_basebackup (Physical Backup)
-- Full physical backup
-- pg_basebackup -D /backups/base_backup -Ft -z -P

-- With WAL files included
-- pg_basebackup -D /backups/base_backup -X stream -P

-- ============================================
-- INCREMENTAL BACKUP (WAL-based)
-- ============================================

-- Configure WAL archiving in postgresql.conf
/*
wal_level = replica
archive_mode = on
archive_command = 'test ! -f /wal_archive/%f && cp %p /wal_archive/%f'
archive_timeout = 300
*/

-- Create base backup
-- pg_basebackup -D /backups/base -Ft -z -P

-- WAL files are automatically archived to /wal_archive/
-- Each WAL file represents incremental changes

-- ============================================
-- DIFFERENTIAL BACKUP
-- ============================================

-- PostgreSQL doesn't have native differential backup
-- Use pg_basebackup for full backup, then WAL for changes

-- Sunday: Full backup
-- pg_basebackup -D /backups/sunday_full -Ft -z -P

-- Monday-Saturday: Archive WAL files (differential from Sunday)
-- WAL files in /wal_archive/ represent all changes since Sunday

-- ============================================
-- TABLE-LEVEL BACKUP
-- ============================================

-- Backup specific table
-- pg_dump -t users dbname > /backups/users_table.sql

-- Backup table with data only (no schema)
-- pg_dump -t users --data-only dbname > /backups/users_data.sql

-- Backup table schema only (no data)
-- pg_dump -t users --schema-only dbname > /backups/users_schema.sql

-- ============================================
-- SCHEMA-LEVEL BACKUP
-- ============================================

-- Backup specific schema
-- pg_dump -n public dbname > /backups/public_schema.sql

-- Backup multiple schemas
-- pg_dump -n schema1 -n schema2 dbname > /backups/multiple_schemas.sql

-- ============================================
-- COMPRESSED BACKUP
-- ============================================

-- Using custom format (compressed by default)
-- pg_dump -Fc dbname > /backups/compressed.dump

-- Using gzip compression
-- pg_dump dbname | gzip > /backups/compressed.sql.gz

-- Using parallel dump for large databases
-- pg_dump -Fd -j 4 dbname -f /backups/parallel_backup/

-- ============================================
-- BACKUP WITH EXCLUSIONS
-- ============================================

-- Exclude specific tables
-- pg_dump --exclude-table=logs --exclude-table=temp_data dbname > /backups/excluded.sql

-- Exclude table data but keep schema
-- pg_dump --exclude-table-data=logs dbname > /backups/no_logs_data.sql

-- ============================================
-- BACKUP VERIFICATION
-- ============================================

-- Create test database for verification
CREATE DATABASE backup_test;

-- Restore backup to test database
-- pg_restore -d backup_test /backups/dbname_full_backup.dump

-- Verify table counts
SELECT 
    schemaname,
    tablename,
    n_live_tup as row_count
FROM pg_stat_user_tables
ORDER BY n_live_tup DESC;

-- Verify database size
SELECT pg_size_pretty(pg_database_size('backup_test'));

-- Compare with original
SELECT pg_size_pretty(pg_database_size('original_db'));

-- Drop test database
DROP DATABASE backup_test;

-- ============================================
-- BACKUP SCHEDULING (Cron Examples)
-- ============================================

-- Daily full backup at 2 AM
-- 0 2 * * * pg_dump -Fc mydb > /backups/daily/mydb_$(date +\%Y\%m\%d).dump

-- Weekly full backup on Sunday at 3 AM
-- 0 3 * * 0 pg_dump -Fc mydb > /backups/weekly/mydb_$(date +\%Y\%m\%d).dump

-- Hourly WAL archiving
-- 0 * * * * rsync -av /wal_archive/ /backups/wal/

-- ============================================
-- BACKUP RETENTION POLICY
-- ============================================

-- Keep daily backups for 7 days
-- find /backups/daily/ -name "*.dump" -mtime +7 -delete

-- Keep weekly backups for 4 weeks
-- find /backups/weekly/ -name "*.dump" -mtime +28 -delete

-- Keep monthly backups for 12 months
-- find /backups/monthly/ -name "*.dump" -mtime +365 -delete

-- ============================================
-- BACKUP TO REMOTE LOCATION
-- ============================================

-- Backup and upload to S3
-- pg_dump -Fc mydb | aws s3 cp - s3://my-bucket/backups/mydb_$(date +\%Y\%m\%d).dump

-- Backup and rsync to remote server
-- pg_dump -Fc mydb > /tmp/backup.dump && rsync -av /tmp/backup.dump user@remote:/backups/

-- ============================================
-- BACKUP MONITORING
-- ============================================

-- Create backup log table
CREATE TABLE IF NOT EXISTS backup_log (
    backup_id SERIAL PRIMARY KEY,
    backup_type VARCHAR(50) NOT NULL,
    backup_size BIGINT,
    backup_duration INTERVAL,
    backup_status VARCHAR(20),
    backup_path TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Log backup execution
CREATE OR REPLACE FUNCTION log_backup(
    p_type VARCHAR,
    p_size BIGINT,
    p_duration INTERVAL,
    p_status VARCHAR,
    p_path TEXT
) RETURNS INTEGER AS $$
DECLARE
    v_backup_id INTEGER;
BEGIN
    INSERT INTO backup_log (backup_type, backup_size, backup_duration, backup_status, backup_path)
    VALUES (p_type, p_size, p_duration, p_status, p_path)
    RETURNING backup_id INTO v_backup_id;
    
    RETURN v_backup_id;
END;
$$ LANGUAGE plpgsql;

-- Query backup history
SELECT 
    backup_type,
    COUNT(*) as backup_count,
    AVG(backup_size) as avg_size,
    AVG(backup_duration) as avg_duration,
    SUM(CASE WHEN backup_status = 'success' THEN 1 ELSE 0 END) as successful,
    SUM(CASE WHEN backup_status = 'failed' THEN 1 ELSE 0 END) as failed
FROM backup_log
WHERE created_at > CURRENT_DATE - INTERVAL '30 days'
GROUP BY backup_type;

-- ============================================
-- BACKUP BEST PRACTICES
-- ============================================

/*
1. 3-2-1 Rule:
   - 3 copies of data
   - 2 different media types
   - 1 copy offsite

2. Regular Testing:
   - Test restore monthly
   - Verify backup integrity
   - Document restore procedures

3. Encryption:
   - Encrypt backups at rest
   - Use secure transfer protocols
   - Manage encryption keys securely

4. Monitoring:
   - Alert on backup failures
   - Track backup sizes and durations
   - Monitor storage capacity

5. Documentation:
   - Document backup procedures
   - Maintain runbooks
   - Update contact information
*/

-- ============================================
-- CLEANUP
-- ============================================

-- DROP TABLE IF EXISTS backup_log CASCADE;
-- DROP FUNCTION IF EXISTS log_backup CASCADE;
