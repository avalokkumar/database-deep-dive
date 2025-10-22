-- ============================================
-- Point-in-Time Recovery (PITR) Examples
-- PostgreSQL WAL-based recovery
-- ============================================

-- ============================================
-- SETUP: Enable WAL Archiving
-- ============================================

-- Configure postgresql.conf
/*
wal_level = replica
archive_mode = on
archive_command = 'test ! -f /wal_archive/%f && cp %p /wal_archive/%f'
archive_timeout = 300
max_wal_senders = 3
wal_keep_size = 1GB
*/

-- Reload configuration
SELECT pg_reload_conf();

-- Verify archiving is enabled
SHOW archive_mode;
SHOW archive_command;

-- Check archiver status
SELECT 
    archived_count,
    last_archived_wal,
    last_archived_time,
    failed_count,
    last_failed_wal,
    last_failed_time
FROM pg_stat_archiver;

-- ============================================
-- STEP 1: Create Base Backup
-- ============================================

-- Take base backup (run from shell)
-- pg_basebackup -D /backups/base_backup -Ft -z -P -X stream

-- Or using pg_start_backup/pg_stop_backup
SELECT pg_start_backup('base_backup_label', false, false);

-- Copy data directory while backup is running
-- rsync -av /var/lib/postgresql/data/ /backups/base_backup/

SELECT pg_stop_backup(false, true);

-- ============================================
-- STEP 2: Simulate Normal Operations
-- ============================================

-- Create test table
CREATE TABLE pitr_test (
    id SERIAL PRIMARY KEY,
    data TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Insert data at different times
INSERT INTO pitr_test (data) VALUES ('Data at 10:00 AM');
-- Note the time: 2024-01-20 10:00:00

INSERT INTO pitr_test (data) VALUES ('Data at 10:30 AM');
-- Note the time: 2024-01-20 10:30:00

INSERT INTO pitr_test (data) VALUES ('Data at 11:00 AM');
-- Note the time: 2024-01-20 11:00:00

-- Verify data
SELECT * FROM pitr_test;

-- ============================================
-- STEP 3: Simulate Data Corruption
-- ============================================

-- Accidental deletion at 11:15 AM
DELETE FROM pitr_test WHERE id <= 2;

-- Or table drop
-- DROP TABLE pitr_test;

-- Realize mistake and need to recover to 11:00 AM

-- ============================================
-- STEP 4: Perform Point-in-Time Recovery
-- ============================================

-- Stop PostgreSQL
-- systemctl stop postgresql

-- Remove corrupted data directory
-- rm -rf /var/lib/postgresql/data/*

-- Restore base backup
-- tar -xzf /backups/base_backup/base.tar.gz -C /var/lib/postgresql/data/

-- Create recovery configuration
-- Create file: /var/lib/postgresql/data/recovery.signal

-- Configure recovery in postgresql.conf or postgresql.auto.conf
/*
restore_command = 'cp /wal_archive/%f %p'
recovery_target_time = '2024-01-20 11:00:00'
recovery_target_action = 'promote'
*/

-- Start PostgreSQL (will enter recovery mode)
-- systemctl start postgresql

-- Monitor recovery progress
SELECT 
    pg_is_in_recovery(),
    pg_last_wal_replay_lsn(),
    pg_last_xact_replay_timestamp();

-- Once recovery completes, verify data
SELECT * FROM pitr_test;
-- Should show data up to 11:00 AM

-- ============================================
-- RECOVERY TARGET OPTIONS
-- ============================================

-- Recover to specific time
/*
recovery_target_time = '2024-01-20 11:00:00'
*/

-- Recover to specific transaction ID
/*
recovery_target_xid = '12345'
*/

-- Recover to specific WAL location
/*
recovery_target_lsn = '0/3000000'
*/

-- Recover to named restore point
/*
recovery_target_name = 'before_migration'
*/

-- Recover to end of available WAL
/*
recovery_target = 'immediate'
*/

-- ============================================
-- CREATE RESTORE POINTS
-- ============================================

-- Create named restore point before risky operation
SELECT pg_create_restore_point('before_data_migration');

-- Perform risky operation
UPDATE users SET status = 'migrated';

-- If something goes wrong, recover to restore point
/*
recovery_target_name = 'before_data_migration'
*/

-- ============================================
-- RECOVERY SCENARIOS
-- ============================================

-- Scenario 1: Recover to just before corruption
/*
# Corruption detected at 14:30
# Last known good state at 14:25

recovery_target_time = '2024-01-20 14:25:00'
recovery_target_action = 'promote'
*/

-- Scenario 2: Recover to specific transaction
/*
# Bad transaction ID: 54321
# Recover to transaction before it

recovery_target_xid = '54320'
recovery_target_inclusive = false
recovery_target_action = 'promote'
*/

-- Scenario 3: Recover and pause for inspection
/*
recovery_target_time = '2024-01-20 14:25:00'
recovery_target_action = 'pause'
*/

-- After pausing, can inspect and then promote
SELECT pg_wal_replay_resume();

-- ============================================
-- MONITORING RECOVERY
-- ============================================

-- Check if in recovery mode
SELECT pg_is_in_recovery();

-- Get recovery progress
SELECT 
    pg_last_wal_receive_lsn() AS receive_lsn,
    pg_last_wal_replay_lsn() AS replay_lsn,
    pg_last_xact_replay_timestamp() AS last_replay_time,
    now() - pg_last_xact_replay_timestamp() AS replay_lag;

-- View recovery configuration
SELECT name, setting 
FROM pg_settings 
WHERE name LIKE 'recovery%' OR name LIKE 'restore%';

-- ============================================
-- TIMELINE MANAGEMENT
-- ============================================

-- After recovery, PostgreSQL creates new timeline
SELECT * FROM pg_control_checkpoint();

-- View timeline history
-- cat /var/lib/postgresql/data/pg_wal/00000002.history

-- Recover along specific timeline
/*
recovery_target_timeline = '2'
*/

-- ============================================
-- CONTINUOUS ARCHIVING SETUP
-- ============================================

-- Create archive directory
-- mkdir -p /wal_archive
-- chown postgres:postgres /wal_archive

-- Configure archive command with error handling
/*
archive_command = 'test ! -f /wal_archive/%f && cp %p /wal_archive/%f || exit 0'
*/

-- Or with rsync to remote location
/*
archive_command = 'rsync -a %p user@backup-server:/wal_archive/%f'
*/

-- Or with AWS S3
/*
archive_command = 'aws s3 cp %p s3://my-bucket/wal_archive/%f'
*/

-- ============================================
-- VERIFY WAL ARCHIVING
-- ============================================

-- Force WAL switch to test archiving
SELECT pg_switch_wal();

-- Check if WAL was archived
SELECT 
    last_archived_wal,
    last_archived_time,
    last_failed_wal,
    last_failed_time
FROM pg_stat_archiver;

-- List archived WAL files
-- ls -lh /wal_archive/

-- ============================================
-- RECOVERY TESTING
-- ============================================

-- Create test scenario
CREATE TABLE recovery_test (
    id SERIAL PRIMARY KEY,
    checkpoint VARCHAR(50),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Insert checkpoints
INSERT INTO recovery_test (checkpoint) VALUES ('Checkpoint 1');
SELECT pg_sleep(5);

INSERT INTO recovery_test (checkpoint) VALUES ('Checkpoint 2');
SELECT pg_sleep(5);

INSERT INTO recovery_test (checkpoint) VALUES ('Checkpoint 3');
SELECT pg_sleep(5);

-- Note current time for recovery target
SELECT now();

INSERT INTO recovery_test (checkpoint) VALUES ('Checkpoint 4 - To be removed');

-- Test recovery to before Checkpoint 4
-- Follow PITR steps with recovery_target_time set to before Checkpoint 4

-- ============================================
-- RECOVERY VALIDATION
-- ============================================

-- After recovery, validate data integrity
SELECT COUNT(*) FROM pitr_test;

-- Check for missing data
SELECT 
    MIN(created_at) as earliest_record,
    MAX(created_at) as latest_record,
    COUNT(*) as total_records
FROM pitr_test;

-- Verify referential integrity
SELECT 
    conname,
    conrelid::regclass,
    confrelid::regclass
FROM pg_constraint
WHERE contype = 'f';

-- Check for orphaned records
-- (depends on your schema)

-- ============================================
-- CLEANUP OLD WAL FILES
-- ============================================

-- WAL files older than base backup can be removed
-- Keep WAL files for last 7 days
-- find /wal_archive/ -name "*.wal" -mtime +7 -delete

-- Or use pg_archivecleanup
-- pg_archivecleanup /wal_archive/ 000000010000000000000010

-- ============================================
-- BEST PRACTICES
-- ============================================

/*
1. Regular Base Backups:
   - Weekly full backups
   - Keep multiple base backups
   - Test restore procedures

2. WAL Archiving:
   - Archive to multiple locations
   - Monitor archive lag
   - Verify archive integrity

3. Recovery Testing:
   - Test PITR monthly
   - Document recovery procedures
   - Measure recovery time

4. Monitoring:
   - Alert on archive failures
   - Track WAL generation rate
   - Monitor archive storage

5. Documentation:
   - Document recovery procedures
   - Maintain timeline history
   - Update contact information
*/

-- ============================================
-- CLEANUP
-- ============================================

-- DROP TABLE IF EXISTS pitr_test CASCADE;
-- DROP TABLE IF EXISTS recovery_test CASCADE;
