-- ============================================
-- Database Monitoring Queries
-- PostgreSQL performance monitoring
-- ============================================

-- ============================================
-- CONNECTION MONITORING
-- ============================================

-- Current active connections
SELECT 
    pid,
    usename,
    application_name,
    client_addr,
    client_port,
    backend_start,
    state,
    state_change,
    query_start,
    query
FROM pg_stat_activity
WHERE state != 'idle'
ORDER BY query_start;

-- Connection count by state
SELECT 
    state,
    COUNT(*) as connection_count
FROM pg_stat_activity
GROUP BY state
ORDER BY connection_count DESC;

-- Connection count by user
SELECT 
    usename,
    COUNT(*) as connection_count,
    MAX(backend_start) as latest_connection
FROM pg_stat_activity
GROUP BY usename
ORDER BY connection_count DESC;

-- Long-running queries (> 5 minutes)
SELECT 
    pid,
    now() - query_start AS duration,
    usename,
    query
FROM pg_stat_activity
WHERE state = 'active'
  AND now() - query_start > interval '5 minutes'
ORDER BY duration DESC;

-- ============================================
-- QUERY PERFORMANCE MONITORING
-- ============================================

-- Slow queries from pg_stat_statements
SELECT 
    query,
    calls,
    total_exec_time,
    mean_exec_time,
    max_exec_time,
    stddev_exec_time,
    rows
FROM pg_stat_statements
ORDER BY mean_exec_time DESC
LIMIT 20;

-- Most frequently executed queries
SELECT 
    query,
    calls,
    total_exec_time,
    mean_exec_time,
    rows
FROM pg_stat_statements
ORDER BY calls DESC
LIMIT 20;

-- Queries with highest total time
SELECT 
    query,
    calls,
    total_exec_time,
    mean_exec_time,
    (total_exec_time / SUM(total_exec_time) OVER ()) * 100 AS percent_total_time
FROM pg_stat_statements
ORDER BY total_exec_time DESC
LIMIT 20;

-- ============================================
-- TABLE STATISTICS
-- ============================================

-- Table sizes
SELECT 
    schemaname,
    tablename,
    pg_size_pretty(pg_total_relation_size(schemaname||'.'||tablename)) AS total_size,
    pg_size_pretty(pg_relation_size(schemaname||'.'||tablename)) AS table_size,
    pg_size_pretty(pg_total_relation_size(schemaname||'.'||tablename) - pg_relation_size(schemaname||'.'||tablename)) AS index_size
FROM pg_tables
WHERE schemaname = 'public'
ORDER BY pg_total_relation_size(schemaname||'.'||tablename) DESC;

-- Table bloat estimation
SELECT 
    schemaname,
    tablename,
    n_live_tup,
    n_dead_tup,
    round(100 * n_dead_tup / NULLIF(n_live_tup + n_dead_tup, 0), 2) AS dead_tuple_percent,
    last_vacuum,
    last_autovacuum
FROM pg_stat_user_tables
WHERE n_dead_tup > 1000
ORDER BY dead_tuple_percent DESC;

-- Table access patterns
SELECT 
    schemaname,
    tablename,
    seq_scan,
    seq_tup_read,
    idx_scan,
    idx_tup_fetch,
    n_tup_ins,
    n_tup_upd,
    n_tup_del,
    n_live_tup,
    n_dead_tup
FROM pg_stat_user_tables
ORDER BY seq_scan DESC;

-- Tables with missing indexes (high seq_scan, low idx_scan)
SELECT 
    schemaname,
    tablename,
    seq_scan,
    idx_scan,
    n_live_tup,
    pg_size_pretty(pg_relation_size(schemaname||'.'||tablename)) AS table_size
FROM pg_stat_user_tables
WHERE seq_scan > 1000
  AND idx_scan < seq_scan
  AND n_live_tup > 10000
ORDER BY seq_scan DESC;

-- ============================================
-- INDEX MONITORING
-- ============================================

-- Index usage statistics
SELECT 
    schemaname,
    tablename,
    indexname,
    idx_scan,
    idx_tup_read,
    idx_tup_fetch,
    pg_size_pretty(pg_relation_size(indexrelid)) AS index_size
FROM pg_stat_user_indexes
ORDER BY idx_scan DESC;

-- Unused indexes (never scanned)
SELECT 
    schemaname,
    tablename,
    indexname,
    pg_size_pretty(pg_relation_size(indexrelid)) AS index_size
FROM pg_stat_user_indexes
WHERE idx_scan = 0
  AND indexrelname NOT LIKE '%_pkey'
ORDER BY pg_relation_size(indexrelid) DESC;

-- Index bloat
SELECT 
    schemaname,
    tablename,
    indexname,
    pg_size_pretty(pg_relation_size(indexrelid)) AS index_size,
    idx_scan,
    idx_tup_read,
    idx_tup_fetch
FROM pg_stat_user_indexes
WHERE pg_relation_size(indexrelid) > 10 * 1024 * 1024  -- > 10MB
ORDER BY pg_relation_size(indexrelid) DESC;

-- ============================================
-- CACHE HIT RATIO
-- ============================================

-- Buffer cache hit ratio (should be > 99%)
SELECT 
    sum(heap_blks_read) as heap_read,
    sum(heap_blks_hit) as heap_hit,
    sum(heap_blks_hit) / (sum(heap_blks_hit) + sum(heap_blks_read)) as cache_hit_ratio
FROM pg_statio_user_tables;

-- Index cache hit ratio
SELECT 
    sum(idx_blks_read) as idx_read,
    sum(idx_blks_hit) as idx_hit,
    sum(idx_blks_hit) / NULLIF(sum(idx_blks_hit) + sum(idx_blks_read), 0) as idx_cache_hit_ratio
FROM pg_statio_user_indexes;

-- ============================================
-- LOCK MONITORING
-- ============================================

-- Current locks
SELECT 
    locktype,
    database,
    relation::regclass,
    page,
    tuple,
    virtualxid,
    transactionid,
    mode,
    granted,
    pid
FROM pg_locks
WHERE NOT granted
ORDER BY pid;

-- Blocking queries
SELECT 
    blocked_locks.pid AS blocked_pid,
    blocked_activity.usename AS blocked_user,
    blocking_locks.pid AS blocking_pid,
    blocking_activity.usename AS blocking_user,
    blocked_activity.query AS blocked_statement,
    blocking_activity.query AS blocking_statement
FROM pg_catalog.pg_locks blocked_locks
JOIN pg_catalog.pg_stat_activity blocked_activity ON blocked_activity.pid = blocked_locks.pid
JOIN pg_catalog.pg_locks blocking_locks 
    ON blocking_locks.locktype = blocked_locks.locktype
    AND blocking_locks.database IS NOT DISTINCT FROM blocked_locks.database
    AND blocking_locks.relation IS NOT DISTINCT FROM blocked_locks.relation
    AND blocking_locks.page IS NOT DISTINCT FROM blocked_locks.page
    AND blocking_locks.tuple IS NOT DISTINCT FROM blocked_locks.tuple
    AND blocking_locks.virtualxid IS NOT DISTINCT FROM blocked_locks.virtualxid
    AND blocking_locks.transactionid IS NOT DISTINCT FROM blocked_locks.transactionid
    AND blocking_locks.classid IS NOT DISTINCT FROM blocked_locks.classid
    AND blocking_locks.objid IS NOT DISTINCT FROM blocked_locks.objid
    AND blocking_locks.objsubid IS NOT DISTINCT FROM blocked_locks.objsubid
    AND blocking_locks.pid != blocked_locks.pid
JOIN pg_catalog.pg_stat_activity blocking_activity ON blocking_activity.pid = blocking_locks.pid
WHERE NOT blocked_locks.granted;

-- ============================================
-- VACUUM AND AUTOVACUUM MONITORING
-- ============================================

-- Vacuum statistics
SELECT 
    schemaname,
    tablename,
    last_vacuum,
    last_autovacuum,
    vacuum_count,
    autovacuum_count,
    n_dead_tup,
    n_live_tup,
    round(100 * n_dead_tup / NULLIF(n_live_tup + n_dead_tup, 0), 2) AS dead_ratio
FROM pg_stat_user_tables
ORDER BY n_dead_tup DESC;

-- Tables that need vacuum
SELECT 
    schemaname,
    tablename,
    n_dead_tup,
    n_live_tup,
    round(100 * n_dead_tup / NULLIF(n_live_tup + n_dead_tup, 0), 2) AS dead_ratio,
    last_autovacuum
FROM pg_stat_user_tables
WHERE n_dead_tup > 1000
  AND round(100 * n_dead_tup / NULLIF(n_live_tup + n_dead_tup, 0), 2) > 10
ORDER BY dead_ratio DESC;

-- ============================================
-- REPLICATION MONITORING
-- ============================================

-- Replication status
SELECT 
    client_addr,
    application_name,
    state,
    sync_state,
    sent_lsn,
    write_lsn,
    flush_lsn,
    replay_lsn,
    pg_wal_lsn_diff(sent_lsn, replay_lsn) AS lag_bytes,
    write_lag,
    flush_lag,
    replay_lag
FROM pg_stat_replication;

-- ============================================
-- DATABASE SIZE MONITORING
-- ============================================

-- Database sizes
SELECT 
    datname,
    pg_size_pretty(pg_database_size(datname)) AS size
FROM pg_database
ORDER BY pg_database_size(datname) DESC;

-- Tablespace usage
SELECT 
    spcname,
    pg_size_pretty(pg_tablespace_size(spcname)) AS size
FROM pg_tablespace;

-- ============================================
-- TRANSACTION MONITORING
-- ============================================

-- Long-running transactions
SELECT 
    pid,
    now() - xact_start AS duration,
    usename,
    query,
    state
FROM pg_stat_activity
WHERE xact_start IS NOT NULL
  AND now() - xact_start > interval '5 minutes'
ORDER BY duration DESC;

-- Transaction ID wraparound monitoring
SELECT 
    datname,
    age(datfrozenxid) AS xid_age,
    2147483647 - age(datfrozenxid) AS xids_remaining,
    round(100 * age(datfrozenxid) / 2147483647::numeric, 2) AS percent_towards_wraparound
FROM pg_database
ORDER BY age(datfrozenxid) DESC;

-- ============================================
-- CHECKPOINT MONITORING
-- ============================================

-- Checkpoint statistics
SELECT 
    checkpoints_timed,
    checkpoints_req,
    checkpoint_write_time,
    checkpoint_sync_time,
    buffers_checkpoint,
    buffers_clean,
    buffers_backend,
    stats_reset
FROM pg_stat_bgwriter;

-- ============================================
-- CUSTOM MONITORING VIEWS
-- ============================================

-- Create comprehensive monitoring view
CREATE OR REPLACE VIEW database_health AS
SELECT 
    'connections' AS metric,
    COUNT(*)::TEXT AS value,
    CASE 
        WHEN COUNT(*) > 80 THEN 'warning'
        WHEN COUNT(*) > 95 THEN 'critical'
        ELSE 'ok'
    END AS status
FROM pg_stat_activity
UNION ALL
SELECT 
    'cache_hit_ratio',
    round(sum(heap_blks_hit) / NULLIF(sum(heap_blks_hit) + sum(heap_blks_read), 0) * 100, 2)::TEXT || '%',
    CASE 
        WHEN sum(heap_blks_hit) / NULLIF(sum(heap_blks_hit) + sum(heap_blks_read), 0) < 0.90 THEN 'warning'
        WHEN sum(heap_blks_hit) / NULLIF(sum(heap_blks_hit) + sum(heap_blks_read), 0) < 0.95 THEN 'ok'
        ELSE 'good'
    END
FROM pg_statio_user_tables
UNION ALL
SELECT 
    'long_running_queries',
    COUNT(*)::TEXT,
    CASE 
        WHEN COUNT(*) > 5 THEN 'warning'
        WHEN COUNT(*) > 10 THEN 'critical'
        ELSE 'ok'
    END
FROM pg_stat_activity
WHERE state = 'active'
  AND now() - query_start > interval '5 minutes';

-- Query the health view
SELECT * FROM database_health;

-- ============================================
-- PERFORMANCE BASELINE
-- ============================================

-- Create baseline snapshot table
CREATE TABLE IF NOT EXISTS performance_baseline (
    snapshot_id SERIAL PRIMARY KEY,
    metric_name VARCHAR(100),
    metric_value NUMERIC,
    snapshot_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Capture baseline
INSERT INTO performance_baseline (metric_name, metric_value)
SELECT 'connections', COUNT(*) FROM pg_stat_activity
UNION ALL
SELECT 'cache_hit_ratio', sum(heap_blks_hit) / NULLIF(sum(heap_blks_hit) + sum(heap_blks_read), 0) * 100 FROM pg_statio_user_tables
UNION ALL
SELECT 'database_size_mb', pg_database_size(current_database()) / 1024.0 / 1024.0;

-- Compare current vs baseline
SELECT 
    b.metric_name,
    b.metric_value AS baseline,
    c.current_value,
    round(((c.current_value - b.metric_value) / NULLIF(b.metric_value, 0)) * 100, 2) AS percent_change
FROM (
    SELECT metric_name, AVG(metric_value) AS metric_value
    FROM performance_baseline
    WHERE snapshot_time > NOW() - INTERVAL '7 days'
    GROUP BY metric_name
) b
JOIN (
    SELECT 'connections' AS metric_name, COUNT(*)::NUMERIC AS current_value FROM pg_stat_activity
) c ON b.metric_name = c.metric_name;

-- ============================================
-- CLEANUP
-- ============================================

-- DROP VIEW IF EXISTS database_health CASCADE;
-- DROP TABLE IF EXISTS performance_baseline CASCADE;
