-- ============================================
-- Replication Monitoring Queries
-- Comprehensive monitoring for PostgreSQL replication
-- ============================================

-- ============================================
-- PRIMARY SERVER MONITORING
-- ============================================

-- 1. Check replication status
SELECT 
    application_name,
    client_addr,
    client_hostname,
    state,
    sync_state,
    sync_priority,
    sent_lsn,
    write_lsn,
    flush_lsn,
    replay_lsn,
    pg_wal_lsn_diff(sent_lsn, write_lsn) AS write_lag_bytes,
    pg_wal_lsn_diff(write_lsn, flush_lsn) AS flush_lag_bytes,
    pg_wal_lsn_diff(flush_lsn, replay_lsn) AS replay_lag_bytes,
    pg_wal_lsn_diff(sent_lsn, replay_lsn) AS total_lag_bytes,
    write_lag,
    flush_lag,
    replay_lag,
    backend_start,
    backend_xmin,
    state_change
FROM pg_stat_replication
ORDER BY application_name;

-- 2. Replication lag in MB
SELECT 
    application_name,
    client_addr,
    pg_wal_lsn_diff(sent_lsn, replay_lsn) / 1024 / 1024 AS lag_mb,
    CASE 
        WHEN pg_wal_lsn_diff(sent_lsn, replay_lsn) < 1024*1024 THEN 'HEALTHY'
        WHEN pg_wal_lsn_diff(sent_lsn, replay_lsn) < 10*1024*1024 THEN 'WARNING'
        ELSE 'CRITICAL'
    END AS health_status
FROM pg_stat_replication;

-- 3. WAL sender processes
SELECT 
    pid,
    usename,
    application_name,
    client_addr,
    backend_start,
    state,
    sent_lsn,
    write_lsn,
    flush_lsn,
    replay_lsn
FROM pg_stat_replication;

-- 4. Replication slots status
SELECT 
    slot_name,
    slot_type,
    database,
    active,
    active_pid,
    xmin,
    catalog_xmin,
    restart_lsn,
    confirmed_flush_lsn,
    pg_wal_lsn_diff(pg_current_wal_lsn(), restart_lsn) AS retained_wal_bytes,
    pg_size_pretty(pg_wal_lsn_diff(pg_current_wal_lsn(), restart_lsn)) AS retained_wal_size
FROM pg_replication_slots;

-- 5. WAL generation rate
SELECT 
    pg_current_wal_lsn() AS current_lsn,
    pg_walfile_name(pg_current_wal_lsn()) AS current_wal_file;

-- 6. Check for replication conflicts
SELECT 
    datname,
    confl_tablespace,
    confl_lock,
    confl_snapshot,
    confl_bufferpin,
    confl_deadlock
FROM pg_stat_database_conflicts
WHERE datname = current_database();

-- ============================================
-- REPLICA SERVER MONITORING
-- ============================================

-- 7. Check if server is in recovery mode
SELECT pg_is_in_recovery();

-- 8. Replication lag on replica
SELECT 
    now() - pg_last_xact_replay_timestamp() AS replication_lag,
    pg_last_xact_replay_timestamp() AS last_replay_time,
    pg_last_wal_receive_lsn() AS receive_lsn,
    pg_last_wal_replay_lsn() AS replay_lsn,
    pg_wal_lsn_diff(pg_last_wal_receive_lsn(), pg_last_wal_replay_lsn()) AS replay_lag_bytes;

-- 9. WAL receiver status
SELECT 
    pid,
    status,
    receive_start_lsn,
    receive_start_tli,
    received_lsn,
    received_tli,
    last_msg_send_time,
    last_msg_receipt_time,
    latest_end_lsn,
    latest_end_time,
    slot_name,
    sender_host,
    sender_port,
    conninfo
FROM pg_stat_wal_receiver;

-- 10. Recovery progress
SELECT 
    pg_last_wal_replay_lsn() AS replay_lsn,
    pg_last_xact_replay_timestamp() AS replay_timestamp,
    now() - pg_last_xact_replay_timestamp() AS lag_time;

-- ============================================
-- MONITORING VIEWS
-- ============================================

-- Create comprehensive monitoring view
CREATE OR REPLACE VIEW replication_health AS
SELECT 
    application_name,
    client_addr,
    state,
    sync_state,
    pg_wal_lsn_diff(sent_lsn, replay_lsn) / 1024 / 1024 AS lag_mb,
    CASE 
        WHEN pg_wal_lsn_diff(sent_lsn, replay_lsn) < 1024*1024 THEN 'HEALTHY'
        WHEN pg_wal_lsn_diff(sent_lsn, replay_lsn) < 10*1024*1024 THEN 'WARNING'
        ELSE 'CRITICAL'
    END AS status,
    write_lag,
    flush_lag,
    replay_lag,
    backend_start
FROM pg_stat_replication;

-- Query the view
SELECT * FROM replication_health;

-- ============================================
-- ALERTING QUERIES
-- ============================================

-- 11. Alert on high replication lag
SELECT 
    application_name,
    pg_wal_lsn_diff(sent_lsn, replay_lsn) / 1024 / 1024 AS lag_mb
FROM pg_stat_replication
WHERE pg_wal_lsn_diff(sent_lsn, replay_lsn) > 10 * 1024 * 1024; -- Alert if > 10MB

-- 12. Alert on inactive replication slots
SELECT 
    slot_name,
    active,
    pg_size_pretty(pg_wal_lsn_diff(pg_current_wal_lsn(), restart_lsn)) AS retained_wal
FROM pg_replication_slots
WHERE NOT active;

-- 13. Alert on replication state
SELECT 
    application_name,
    state,
    sync_state
FROM pg_stat_replication
WHERE state != 'streaming';

-- ============================================
-- PERFORMANCE METRICS
-- ============================================

-- 14. WAL archiving statistics
SELECT 
    archived_count,
    last_archived_wal,
    last_archived_time,
    failed_count,
    last_failed_wal,
    last_failed_time,
    stats_reset
FROM pg_stat_archiver;

-- 15. Replication throughput
SELECT 
    application_name,
    pg_wal_lsn_diff(sent_lsn, '0/0') / 1024 / 1024 AS total_sent_mb,
    pg_wal_lsn_diff(replay_lsn, '0/0') / 1024 / 1024 AS total_replayed_mb
FROM pg_stat_replication;

-- ============================================
-- HISTORICAL MONITORING
-- ============================================

-- Create table to store replication metrics
CREATE TABLE IF NOT EXISTS replication_metrics (
    metric_id SERIAL PRIMARY KEY,
    application_name TEXT,
    lag_bytes BIGINT,
    lag_mb NUMERIC,
    state TEXT,
    sync_state TEXT,
    recorded_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Function to record metrics
CREATE OR REPLACE FUNCTION record_replication_metrics()
RETURNS void AS $$
BEGIN
    INSERT INTO replication_metrics (application_name, lag_bytes, lag_mb, state, sync_state)
    SELECT 
        application_name,
        pg_wal_lsn_diff(sent_lsn, replay_lsn),
        pg_wal_lsn_diff(sent_lsn, replay_lsn) / 1024.0 / 1024.0,
        state,
        sync_state
    FROM pg_stat_replication;
END;
$$ LANGUAGE plpgsql;

-- Schedule with cron (example)
-- SELECT cron.schedule('record-replication-metrics', '* * * * *', 'SELECT record_replication_metrics()');

-- Query historical data
SELECT 
    application_name,
    AVG(lag_mb) AS avg_lag_mb,
    MAX(lag_mb) AS max_lag_mb,
    MIN(lag_mb) AS min_lag_mb,
    COUNT(*) AS sample_count
FROM replication_metrics
WHERE recorded_at > NOW() - INTERVAL '1 hour'
GROUP BY application_name;

-- ============================================
-- CLEANUP
-- ============================================

-- DROP VIEW IF EXISTS replication_health CASCADE;
-- DROP TABLE IF EXISTS replication_metrics CASCADE;
-- DROP FUNCTION IF EXISTS record_replication_metrics CASCADE;
