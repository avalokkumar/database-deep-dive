-- ============================================
-- PostgreSQL Master-Slave Replication Setup
-- Streaming Replication Configuration
-- ============================================

-- ============================================
-- PRIMARY SERVER CONFIGURATION
-- ============================================

-- Step 1: Edit postgresql.conf on PRIMARY
/*
wal_level = replica
max_wal_senders = 10
wal_keep_size = 1GB
synchronous_commit = on
archive_mode = on
archive_command = 'cp %p /var/lib/postgresql/archive/%f'
hot_standby = on
max_replication_slots = 10
*/

-- Step 2: Create replication user on PRIMARY
CREATE USER replicator WITH REPLICATION ENCRYPTED PASSWORD 'replication_password';

-- Grant necessary permissions
GRANT CONNECT ON DATABASE postgres TO replicator;

-- Step 3: Configure pg_hba.conf on PRIMARY
/*
# Allow replication connections
host replication replicator 192.168.1.0/24 md5
host replication replicator ::1/128 md5
*/

-- Step 4: Create replication slot (recommended)
SELECT * FROM pg_create_physical_replication_slot('replica_1_slot');
SELECT * FROM pg_create_physical_replication_slot('replica_2_slot');

-- Verify replication slots
SELECT slot_name, slot_type, active, restart_lsn 
FROM pg_replication_slots;

-- ============================================
-- REPLICA SERVER CONFIGURATION
-- ============================================

-- Step 1: Stop PostgreSQL on REPLICA
-- systemctl stop postgresql

-- Step 2: Remove existing data directory
-- rm -rf /var/lib/postgresql/14/main/*

-- Step 3: Create base backup from PRIMARY
-- pg_basebackup -h primary_host -D /var/lib/postgresql/14/main -U replicator -P -v -R -X stream -C -S replica_1_slot

-- Step 4: Create standby.signal file
-- touch /var/lib/postgresql/14/main/standby.signal

-- Step 5: Configure postgresql.conf on REPLICA
/*
primary_conninfo = 'host=primary_host port=5432 user=replicator password=replication_password application_name=replica1'
primary_slot_name = 'replica_1_slot'
hot_standby = on
max_standby_streaming_delay = 30s
wal_receiver_status_interval = 10s
hot_standby_feedback = on
*/

-- Step 6: Start PostgreSQL on REPLICA
-- systemctl start postgresql

-- ============================================
-- VERIFICATION QUERIES
-- ============================================

-- On PRIMARY: Check replication status
SELECT 
    client_addr AS replica_address,
    application_name,
    state,
    sync_state,
    sent_lsn,
    write_lsn,
    flush_lsn,
    replay_lsn,
    pg_wal_lsn_diff(sent_lsn, replay_lsn) AS lag_bytes,
    pg_wal_lsn_diff(sent_lsn, replay_lsn) / 1024 / 1024 AS lag_mb
FROM pg_stat_replication;

-- On REPLICA: Verify it's in recovery mode
SELECT pg_is_in_recovery();  -- Should return 't' (true)

-- On REPLICA: Check replication lag
SELECT 
    now() - pg_last_xact_replay_timestamp() AS replication_lag,
    pg_last_xact_replay_timestamp() AS last_replay_time,
    pg_last_wal_receive_lsn() AS receive_lsn,
    pg_last_wal_replay_lsn() AS replay_lsn,
    pg_wal_lsn_diff(pg_last_wal_receive_lsn(), pg_last_wal_replay_lsn()) AS replay_lag_bytes;

-- ============================================
-- TESTING REPLICATION
-- ============================================

-- On PRIMARY: Create test table and insert data
CREATE TABLE replication_test (
    id SERIAL PRIMARY KEY,
    data TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO replication_test (data) VALUES 
    ('Test data 1'),
    ('Test data 2'),
    ('Test data 3');

-- Wait a few seconds, then on REPLICA: Verify data
SELECT * FROM replication_test;

-- On PRIMARY: Update data
UPDATE replication_test SET data = 'Updated data' WHERE id = 1;

-- On REPLICA: Verify update
SELECT * FROM replication_test WHERE id = 1;

-- ============================================
-- MONITORING REPLICATION HEALTH
-- ============================================

-- Create monitoring view on PRIMARY
CREATE OR REPLACE VIEW replication_status AS
SELECT 
    application_name,
    client_addr,
    state,
    sync_state,
    sent_lsn,
    write_lsn,
    flush_lsn,
    replay_lsn,
    pg_wal_lsn_diff(sent_lsn, replay_lsn) AS lag_bytes,
    CASE 
        WHEN pg_wal_lsn_diff(sent_lsn, replay_lsn) < 1024*1024 THEN 'HEALTHY'
        WHEN pg_wal_lsn_diff(sent_lsn, replay_lsn) < 10*1024*1024 THEN 'WARNING'
        ELSE 'CRITICAL'
    END AS health_status,
    write_lag,
    flush_lag,
    replay_lag
FROM pg_stat_replication;

-- Query monitoring view
SELECT * FROM replication_status;

-- Create monitoring function for lag
CREATE OR REPLACE FUNCTION check_replication_lag()
RETURNS TABLE (
    replica_name TEXT,
    lag_seconds INTERVAL,
    lag_bytes BIGINT,
    status TEXT
) AS $$
BEGIN
    RETURN QUERY
    SELECT 
        application_name::TEXT,
        now() - pg_last_xact_replay_timestamp(),
        pg_wal_lsn_diff(sent_lsn, replay_lsn),
        CASE 
            WHEN pg_wal_lsn_diff(sent_lsn, replay_lsn) < 1024*1024 THEN 'OK'
            WHEN pg_wal_lsn_diff(sent_lsn, replay_lsn) < 10*1024*1024 THEN 'WARNING'
            ELSE 'CRITICAL'
        END
    FROM pg_stat_replication;
END;
$$ LANGUAGE plpgsql;

-- Use monitoring function
SELECT * FROM check_replication_lag();

-- ============================================
-- SYNCHRONOUS REPLICATION SETUP
-- ============================================

-- On PRIMARY: Configure synchronous replication
-- Edit postgresql.conf:
/*
synchronous_standby_names = 'FIRST 1 (replica1, replica2)'
synchronous_commit = on
*/

-- Reload configuration
SELECT pg_reload_conf();

-- Verify synchronous replica
SELECT 
    application_name,
    sync_state,
    sync_priority
FROM pg_stat_replication
ORDER BY sync_priority;

-- ============================================
-- CASCADING REPLICATION
-- ============================================

-- Setup: PRIMARY -> REPLICA1 -> REPLICA2

-- On REPLICA1: Configure to allow cascading
-- Edit postgresql.conf:
/*
hot_standby = on
max_wal_senders = 5
wal_level = replica
*/

-- On REPLICA2: Point to REPLICA1 instead of PRIMARY
-- Edit postgresql.conf:
/*
primary_conninfo = 'host=replica1_host port=5432 user=replicator password=replication_password'
*/

-- ============================================
-- FAILOVER PROCEDURES
-- ============================================

-- Manual Failover: Promote REPLICA to PRIMARY

-- Step 1: On REPLICA, promote to primary
-- pg_ctl promote -D /var/lib/postgresql/14/main
-- OR
SELECT pg_promote();

-- Step 2: Verify promotion
SELECT pg_is_in_recovery();  -- Should return 'f' (false)

-- Step 3: Update application connection strings to point to new primary

-- Step 4: Reconfigure other replicas to follow new primary
-- Edit postgresql.conf on other replicas:
/*
primary_conninfo = 'host=new_primary_host port=5432 user=replicator password=replication_password'
*/

-- ============================================
-- REPLICATION SLOT MANAGEMENT
-- ============================================

-- View all replication slots
SELECT 
    slot_name,
    slot_type,
    database,
    active,
    restart_lsn,
    confirmed_flush_lsn,
    pg_wal_lsn_diff(pg_current_wal_lsn(), restart_lsn) AS retained_bytes
FROM pg_replication_slots;

-- Drop unused replication slot
SELECT pg_drop_replication_slot('old_replica_slot');

-- Create new replication slot
SELECT pg_create_physical_replication_slot('new_replica_slot');

-- ============================================
-- WAL ARCHIVING
-- ============================================

-- Create archive directory
-- mkdir -p /var/lib/postgresql/archive
-- chown postgres:postgres /var/lib/postgresql/archive

-- Configure WAL archiving in postgresql.conf:
/*
archive_mode = on
archive_command = 'test ! -f /var/lib/postgresql/archive/%f && cp %p /var/lib/postgresql/archive/%f'
archive_timeout = 300
*/

-- Check archiving status
SELECT 
    archived_count,
    last_archived_wal,
    last_archived_time,
    failed_count,
    last_failed_wal,
    last_failed_time
FROM pg_stat_archiver;

-- ============================================
-- PERFORMANCE TUNING
-- ============================================

-- Adjust replication parameters for performance
/*
# postgresql.conf on PRIMARY
max_wal_senders = 10
wal_keep_size = 2GB
max_replication_slots = 10

# postgresql.conf on REPLICA
max_standby_streaming_delay = 30s
hot_standby_feedback = on
wal_receiver_timeout = 60s
*/

-- Monitor WAL generation rate
SELECT 
    pg_current_wal_lsn(),
    pg_walfile_name(pg_current_wal_lsn());

-- Check WAL size
SELECT 
    pg_size_pretty(
        pg_wal_lsn_diff(pg_current_wal_lsn(), replay_lsn)
    ) AS wal_behind
FROM pg_stat_replication;

-- ============================================
-- TROUBLESHOOTING
-- ============================================

-- Check for replication errors
SELECT * FROM pg_stat_replication WHERE state != 'streaming';

-- Check replica connection
SELECT * FROM pg_stat_wal_receiver;

-- View replication conflicts on replica
SELECT * FROM pg_stat_database_conflicts WHERE datname = current_database();

-- Check if replica is lagging
SELECT 
    CASE 
        WHEN pg_last_wal_receive_lsn() = pg_last_wal_replay_lsn() THEN 'Up to date'
        ELSE 'Lagging'
    END AS replication_status,
    pg_wal_lsn_diff(pg_last_wal_receive_lsn(), pg_last_wal_replay_lsn()) AS lag_bytes;

-- ============================================
-- CLEANUP
-- ============================================

-- DROP TABLE IF EXISTS replication_test CASCADE;
-- DROP VIEW IF EXISTS replication_status CASCADE;
-- DROP FUNCTION IF EXISTS check_replication_lag CASCADE;
