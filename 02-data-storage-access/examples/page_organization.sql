-- ============================================
-- Page Organization and Inspection
-- PostgreSQL Internal Storage Analysis
-- ============================================

-- Enable pageinspect extension for page-level analysis
CREATE EXTENSION IF NOT EXISTS pageinspect;

-- Create sample table
DROP TABLE IF EXISTS page_demo CASCADE;

CREATE TABLE page_demo (
    id SERIAL PRIMARY KEY,
    name VARCHAR(100),
    email VARCHAR(100),
    age INTEGER,
    city VARCHAR(50),
    data TEXT
);

-- Insert sample data
INSERT INTO page_demo (name, email, age, city, data)
SELECT 
    'User_' || i,
    'user' || i || '@example.com',
    20 + (i % 50),
    CASE (i % 4)
        WHEN 0 THEN 'New York'
        WHEN 1 THEN 'Los Angeles'
        WHEN 2 THEN 'Chicago'
        ELSE 'Houston'
    END,
    repeat('x', 100)
FROM generate_series(1, 1000) AS i;

-- ============================================
-- SCENARIO 1: Page Header Inspection
-- ============================================

-- Get page header information
SELECT * FROM page_header(get_raw_page('page_demo', 0));

/*
Output columns:
- lsn: Log Sequence Number (for WAL)
- checksum: Page checksum for corruption detection
- flags: Page flags
- lower: Offset to start of free space
- upper: Offset to end of free space
- special: Offset to special space
- pagesize: Page size in bytes
- version: Page layout version
- prune_xid: Transaction ID for pruning
*/

-- ============================================
-- SCENARIO 2: Page Statistics
-- ============================================

-- Get detailed page stats
SELECT 
    *,
    upper - lower AS free_space_bytes,
    round(100.0 * (upper - lower) / pagesize, 2) AS free_space_percent
FROM page_header(get_raw_page('page_demo', 0));

-- ============================================
-- SCENARIO 3: Tuple (Row) Inspection
-- ============================================

-- Inspect individual tuples on a page
SELECT 
    lp AS item_pointer,
    lp_off AS offset,
    lp_flags AS flags,
    lp_len AS length,
    t_xmin AS insert_xid,
    t_xmax AS delete_xid,
    t_ctid AS current_tid
FROM heap_page_items(get_raw_page('page_demo', 0))
LIMIT 10;

/*
Columns explained:
- lp: Line pointer number (tuple identifier within page)
- lp_off: Offset of tuple within page
- lp_flags: Tuple flags (normal, dead, redirected)
- lp_len: Tuple length in bytes
- t_xmin: Transaction that inserted this tuple
- t_xmax: Transaction that deleted this tuple (0 if not deleted)
- t_ctid: Current tuple ID (for updates/chains)
*/

-- ============================================
-- SCENARIO 4: Page Utilization Analysis
-- ============================================

-- Analyze page utilization across entire table
WITH page_stats AS (
    SELECT 
        i AS page_number,
        (page_header(get_raw_page('page_demo', i))).*
    FROM generate_series(0, pg_relation_size('page_demo'::regclass) / 8192 - 1) AS i
)
SELECT 
    page_number,
    pagesize,
    lower,
    upper,
    upper - lower AS free_space,
    round(100.0 * (upper - lower) / pagesize, 2) AS free_percent,
    special
FROM page_stats
ORDER BY page_number
LIMIT 20;

-- ============================================
-- SCENARIO 5: Tuple Density per Page
-- ============================================

-- Count tuples per page
WITH tuple_counts AS (
    SELECT 
        i AS page_number,
        COUNT(*) AS tuple_count,
        SUM(lp_len) AS total_tuple_size,
        AVG(lp_len) AS avg_tuple_size
    FROM generate_series(0, pg_relation_size('page_demo'::regclass) / 8192 - 1) AS i,
         LATERAL heap_page_items(get_raw_page('page_demo', i))
    GROUP BY i
)
SELECT 
    page_number,
    tuple_count,
    total_tuple_size,
    round(avg_tuple_size, 2) AS avg_tuple_size,
    round(100.0 * total_tuple_size / 8192, 2) AS utilization_percent
FROM tuple_counts
ORDER BY page_number
LIMIT 20;

-- ============================================
-- SCENARIO 6: Fragmentation Detection
-- ============================================

-- Detect fragmented pages
WITH page_analysis AS (
    SELECT 
        i AS page_number,
        (page_header(get_raw_page('page_demo', i))).upper - 
        (page_header(get_raw_page('page_demo', i))).lower AS free_space,
        COUNT(*) AS tuple_count
    FROM generate_series(0, pg_relation_size('page_demo'::regclass) / 8192 - 1) AS i,
         LATERAL heap_page_items(get_raw_page('page_demo', i))
    GROUP BY i, free_space
)
SELECT 
    page_number,
    tuple_count,
    free_space,
    CASE 
        WHEN free_space > 2000 AND tuple_count > 0 THEN 'Fragmented'
        WHEN free_space < 500 THEN 'Full'
        ELSE 'Normal'
    END AS status
FROM page_analysis
ORDER BY free_space DESC
LIMIT 20;

-- ============================================
-- SCENARIO 7: Dead Tuple Detection
-- ============================================

-- Find pages with dead tuples
SELECT 
    i AS page_number,
    COUNT(*) FILTER (WHERE t_xmax != 0) AS dead_tuples,
    COUNT(*) FILTER (WHERE t_xmax = 0) AS live_tuples,
    COUNT(*) AS total_tuples,
    round(100.0 * COUNT(*) FILTER (WHERE t_xmax != 0) / COUNT(*), 2) AS dead_percent
FROM generate_series(0, pg_relation_size('page_demo'::regclass) / 8192 - 1) AS i,
     LATERAL heap_page_items(get_raw_page('page_demo', i))
GROUP BY i
HAVING COUNT(*) FILTER (WHERE t_xmax != 0) > 0
ORDER BY dead_percent DESC
LIMIT 10;

-- ============================================
-- SCENARIO 8: Update and Observe HOT Updates
-- ============================================

-- Perform updates
UPDATE page_demo SET age = age + 1 WHERE id <= 100;

-- Check for HOT (Heap-Only Tuple) updates
SELECT 
    i AS page_number,
    COUNT(*) AS total_tuples,
    COUNT(*) FILTER (WHERE t_ctid != '(' || i || ',' || lp || ')') AS updated_tuples,
    COUNT(*) FILTER (WHERE lp_flags = 2) AS hot_updated_tuples
FROM generate_series(0, 5) AS i,
     LATERAL heap_page_items(get_raw_page('page_demo', i))
GROUP BY i
ORDER BY i;

-- ============================================
-- SCENARIO 9: TOAST (The Oversized-Attribute Storage Technique)
-- ============================================

-- Create table with large text field
DROP TABLE IF EXISTS toast_demo CASCADE;

CREATE TABLE toast_demo (
    id SERIAL PRIMARY KEY,
    small_text VARCHAR(100),
    large_text TEXT
);

-- Insert data with varying sizes
INSERT INTO toast_demo (small_text, large_text)
VALUES 
    ('Small', repeat('A', 100)),
    ('Medium', repeat('B', 2000)),
    ('Large', repeat('C', 10000)),
    ('Huge', repeat('D', 100000));

-- Check TOAST table
SELECT 
    relname,
    pg_size_pretty(pg_relation_size(oid)) AS size
FROM pg_class
WHERE relname LIKE 'toast_demo%'
ORDER BY relname;

-- Inspect main table pages
SELECT 
    lp,
    lp_len,
    t_xmin,
    t_xmax,
    CASE 
        WHEN lp_len > 2000 THEN 'Inline'
        WHEN lp_len < 100 THEN 'TOASTed'
        ELSE 'Normal'
    END AS storage_type
FROM heap_page_items(get_raw_page('toast_demo', 0));

-- ============================================
-- SCENARIO 10: Fillfactor and Page Packing
-- ============================================

-- Create table with custom fillfactor
DROP TABLE IF EXISTS fillfactor_demo CASCADE;

CREATE TABLE fillfactor_demo (
    id SERIAL PRIMARY KEY,
    data VARCHAR(100)
) WITH (fillfactor = 70);

-- Insert data
INSERT INTO fillfactor_demo (data)
SELECT 'Data_' || i
FROM generate_series(1, 1000) AS i;

-- Compare page utilization
WITH ff_stats AS (
    SELECT 
        i AS page_number,
        (page_header(get_raw_page('fillfactor_demo', i))).upper - 
        (page_header(get_raw_page('fillfactor_demo', i))).lower AS free_space
    FROM generate_series(0, pg_relation_size('fillfactor_demo'::regclass) / 8192 - 1) AS i
)
SELECT 
    AVG(free_space) AS avg_free_space,
    MIN(free_space) AS min_free_space,
    MAX(free_space) AS max_free_space,
    round(AVG(100.0 * free_space / 8192), 2) AS avg_free_percent
FROM ff_stats;

-- ============================================
-- SCENARIO 11: Vacuum and Page Cleanup
-- ============================================

-- Delete some rows
DELETE FROM page_demo WHERE id % 10 = 0;

-- Check dead tuples before vacuum
SELECT 
    COUNT(*) FILTER (WHERE t_xmax != 0) AS dead_tuples,
    COUNT(*) FILTER (WHERE t_xmax = 0) AS live_tuples
FROM heap_page_items(get_raw_page('page_demo', 0));

-- Run VACUUM
VACUUM VERBOSE page_demo;

-- Check after vacuum
SELECT 
    COUNT(*) FILTER (WHERE t_xmax != 0) AS dead_tuples,
    COUNT(*) FILTER (WHERE t_xmax = 0) AS live_tuples
FROM heap_page_items(get_raw_page('page_demo', 0));

-- ============================================
-- SCENARIO 12: Index Page Inspection
-- ============================================

-- Create index
CREATE INDEX idx_page_demo_name ON page_demo(name);

-- Inspect B-tree index structure
SELECT * FROM bt_metap('idx_page_demo_name');

/*
Output:
- magic: Magic number for B-tree
- version: B-tree version
- root: Root page number
- level: Tree height
- fastroot: Fast root page
- fastlevel: Fast root level
*/

-- Inspect root page
SELECT 
    itemoffset,
    ctid,
    itemlen,
    data
FROM bt_page_items('idx_page_demo_name', 
    (SELECT root FROM bt_metap('idx_page_demo_name')))
LIMIT 10;

-- Get index statistics
SELECT * FROM bt_page_stats('idx_page_demo_name', 1);

-- ============================================
-- SCENARIO 13: Page Checksum Verification
-- ============================================

-- Check if checksums are enabled
SHOW data_checksums;

-- Verify page checksums (if enabled)
SELECT 
    i AS page_number,
    (page_header(get_raw_page('page_demo', i))).checksum AS checksum,
    CASE 
        WHEN (page_header(get_raw_page('page_demo', i))).checksum = 0 
        THEN 'No checksum'
        ELSE 'Checksum present'
    END AS checksum_status
FROM generate_series(0, 10) AS i;

-- ============================================
-- SCENARIO 14: Bloat Estimation
-- ============================================

-- Estimate table bloat
SELECT 
    schemaname,
    tablename,
    pg_size_pretty(pg_total_relation_size(schemaname||'.'||tablename)) AS total_size,
    pg_size_pretty(pg_relation_size(schemaname||'.'||tablename)) AS table_size,
    round(100 * pg_relation_size(schemaname||'.'||tablename)::numeric / 
          NULLIF(pg_total_relation_size(schemaname||'.'||tablename), 0), 2) AS table_percent,
    n_dead_tup,
    n_live_tup,
    round(100 * n_dead_tup::numeric / NULLIF(n_live_tup + n_dead_tup, 0), 2) AS dead_percent
FROM pg_stat_user_tables
WHERE tablename = 'page_demo';

-- ============================================
-- SCENARIO 15: Page-Level Locking
-- ============================================

-- Show page-level lock information
SELECT 
    relation::regclass AS table_name,
    page,
    tuple,
    locktype,
    mode,
    granted
FROM pg_locks
WHERE relation = 'page_demo'::regclass
  AND locktype = 'tuple';

-- ============================================
-- SUMMARY STATISTICS
-- ============================================

-- Comprehensive page analysis
WITH page_summary AS (
    SELECT 
        COUNT(*) AS total_pages,
        SUM((page_header(get_raw_page('page_demo', i))).upper - 
            (page_header(get_raw_page('page_demo', i))).lower) AS total_free_space,
        AVG((page_header(get_raw_page('page_demo', i))).upper - 
            (page_header(get_raw_page('page_demo', i))).lower) AS avg_free_space
    FROM generate_series(0, pg_relation_size('page_demo'::regclass) / 8192 - 1) AS i
),
tuple_summary AS (
    SELECT 
        COUNT(*) AS total_tuples,
        COUNT(*) FILTER (WHERE t_xmax = 0) AS live_tuples,
        COUNT(*) FILTER (WHERE t_xmax != 0) AS dead_tuples,
        AVG(lp_len) AS avg_tuple_size
    FROM generate_series(0, pg_relation_size('page_demo'::regclass) / 8192 - 1) AS i,
         LATERAL heap_page_items(get_raw_page('page_demo', i))
)
SELECT 
    'Page Statistics' AS category,
    total_pages AS value
FROM page_summary
UNION ALL
SELECT 
    'Total Free Space',
    pg_size_pretty(total_free_space::bigint)
FROM page_summary
UNION ALL
SELECT 
    'Avg Free Space per Page',
    round(avg_free_space, 2)::text || ' bytes'
FROM page_summary
UNION ALL
SELECT 
    'Total Tuples',
    total_tuples::text
FROM tuple_summary
UNION ALL
SELECT 
    'Live Tuples',
    live_tuples::text
FROM tuple_summary
UNION ALL
SELECT 
    'Dead Tuples',
    dead_tuples::text
FROM tuple_summary
UNION ALL
SELECT 
    'Avg Tuple Size',
    round(avg_tuple_size, 2)::text || ' bytes'
FROM tuple_summary;

-- ============================================
-- CLEANUP
-- ============================================

-- DROP TABLE IF EXISTS page_demo CASCADE;
-- DROP TABLE IF EXISTS toast_demo CASCADE;
-- DROP TABLE IF EXISTS fillfactor_demo CASCADE;
-- DROP EXTENSION IF EXISTS pageinspect CASCADE;
