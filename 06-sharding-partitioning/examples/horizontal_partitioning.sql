-- ============================================
-- Horizontal Partitioning Examples
-- PostgreSQL Native Partitioning
-- ============================================

-- ============================================
-- RANGE PARTITIONING
-- ============================================

-- Create partitioned table by date range
DROP TABLE IF EXISTS orders CASCADE;

CREATE TABLE orders (
    order_id BIGSERIAL,
    customer_id INTEGER NOT NULL,
    order_date DATE NOT NULL,
    total_amount DECIMAL(10, 2) NOT NULL,
    status VARCHAR(50) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) PARTITION BY RANGE (order_date);

-- Create partitions for each quarter
CREATE TABLE orders_2023_q1 PARTITION OF orders
    FOR VALUES FROM ('2023-01-01') TO ('2023-04-01');

CREATE TABLE orders_2023_q2 PARTITION OF orders
    FOR VALUES FROM ('2023-04-01') TO ('2023-07-01');

CREATE TABLE orders_2023_q3 PARTITION OF orders
    FOR VALUES FROM ('2023-07-01') TO ('2023-10-01');

CREATE TABLE orders_2023_q4 PARTITION OF orders
    FOR VALUES FROM ('2023-10-01') TO ('2024-01-01');

CREATE TABLE orders_2024_q1 PARTITION OF orders
    FOR VALUES FROM ('2024-01-01') TO ('2024-04-01');

-- Create indexes on partitions
CREATE INDEX idx_orders_2023_q1_customer ON orders_2023_q1(customer_id);
CREATE INDEX idx_orders_2023_q2_customer ON orders_2023_q2(customer_id);
CREATE INDEX idx_orders_2023_q3_customer ON orders_2023_q3(customer_id);
CREATE INDEX idx_orders_2023_q4_customer ON orders_2023_q4(customer_id);
CREATE INDEX idx_orders_2024_q1_customer ON orders_2024_q1(customer_id);

-- Insert sample data
INSERT INTO orders (customer_id, order_date, total_amount, status)
SELECT 
    (random() * 1000)::INTEGER + 1,
    DATE '2023-01-01' + (random() * 365)::INTEGER,
    (random() * 1000)::DECIMAL(10, 2) + 10,
    CASE (random() * 3)::INTEGER
        WHEN 0 THEN 'pending'
        WHEN 1 THEN 'completed'
        ELSE 'cancelled'
    END
FROM generate_series(1, 100000);

-- Query with partition pruning
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM orders 
WHERE order_date BETWEEN '2023-04-01' AND '2023-06-30';
-- Only scans orders_2023_q2 partition

-- Query without partition pruning
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM orders 
WHERE status = 'completed';
-- Scans all partitions

-- ============================================
-- LIST PARTITIONING
-- ============================================

-- Create partitioned table by list
DROP TABLE IF EXISTS users CASCADE;

CREATE TABLE users (
    user_id BIGSERIAL,
    username VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,
    country VARCHAR(2) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) PARTITION BY LIST (country);

-- Create partitions for different regions
CREATE TABLE users_us PARTITION OF users
    FOR VALUES IN ('US');

CREATE TABLE users_eu PARTITION OF users
    FOR VALUES IN ('UK', 'DE', 'FR', 'IT', 'ES');

CREATE TABLE users_asia PARTITION OF users
    FOR VALUES IN ('JP', 'CN', 'IN', 'KR');

CREATE TABLE users_other PARTITION OF users
    DEFAULT;

-- Insert sample data
INSERT INTO users (username, email, country)
SELECT 
    'user_' || i,
    'user' || i || '@example.com',
    CASE (random() * 10)::INTEGER
        WHEN 0 THEN 'US'
        WHEN 1 THEN 'UK'
        WHEN 2 THEN 'DE'
        WHEN 3 THEN 'JP'
        WHEN 4 THEN 'CN'
        ELSE 'BR'
    END
FROM generate_series(1, 50000) AS i;

-- Query specific partition
EXPLAIN (ANALYZE)
SELECT * FROM users WHERE country = 'US';
-- Only scans users_us partition

-- ============================================
-- HASH PARTITIONING
-- ============================================

-- Create hash partitioned table
DROP TABLE IF EXISTS events CASCADE;

CREATE TABLE events (
    event_id BIGSERIAL,
    user_id INTEGER NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    event_data JSONB,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) PARTITION BY HASH (user_id);

-- Create hash partitions
CREATE TABLE events_0 PARTITION OF events
    FOR VALUES WITH (MODULUS 4, REMAINDER 0);

CREATE TABLE events_1 PARTITION OF events
    FOR VALUES WITH (MODULUS 4, REMAINDER 1);

CREATE TABLE events_2 PARTITION OF events
    FOR VALUES WITH (MODULUS 4, REMAINDER 2);

CREATE TABLE events_3 PARTITION OF events
    FOR VALUES WITH (MODULUS 4, REMAINDER 3);

-- Insert sample data
INSERT INTO events (user_id, event_type, event_data)
SELECT 
    (random() * 10000)::INTEGER + 1,
    CASE (random() * 3)::INTEGER
        WHEN 0 THEN 'login'
        WHEN 1 THEN 'purchase'
        ELSE 'logout'
    END,
    jsonb_build_object('timestamp', now(), 'ip', '192.168.1.' || (random() * 255)::INTEGER)
FROM generate_series(1, 100000);

-- Query distribution across partitions
SELECT 
    'events_0' AS partition,
    COUNT(*) AS row_count,
    pg_size_pretty(pg_relation_size('events_0')) AS size
FROM events_0
UNION ALL
SELECT 'events_1', COUNT(*), pg_size_pretty(pg_relation_size('events_1')) FROM events_1
UNION ALL
SELECT 'events_2', COUNT(*), pg_size_pretty(pg_relation_size('events_2')) FROM events_2
UNION ALL
SELECT 'events_3', COUNT(*), pg_size_pretty(pg_relation_size('events_3')) FROM events_3;

-- ============================================
-- MULTI-LEVEL PARTITIONING
-- ============================================

-- Create table with multi-level partitioning
DROP TABLE IF EXISTS sales CASCADE;

CREATE TABLE sales (
    sale_id BIGSERIAL,
    product_id INTEGER NOT NULL,
    region VARCHAR(50) NOT NULL,
    sale_date DATE NOT NULL,
    amount DECIMAL(10, 2) NOT NULL
) PARTITION BY RANGE (sale_date);

-- Create yearly partitions
CREATE TABLE sales_2023 PARTITION OF sales
    FOR VALUES FROM ('2023-01-01') TO ('2024-01-01')
    PARTITION BY LIST (region);

-- Create region sub-partitions for 2023
CREATE TABLE sales_2023_north PARTITION OF sales_2023
    FOR VALUES IN ('North');

CREATE TABLE sales_2023_south PARTITION OF sales_2023
    FOR VALUES IN ('South');

CREATE TABLE sales_2023_east PARTITION OF sales_2023
    FOR VALUES IN ('East');

CREATE TABLE sales_2023_west PARTITION OF sales_2023
    FOR VALUES IN ('West');

-- Insert sample data
INSERT INTO sales (product_id, region, sale_date, amount)
SELECT 
    (random() * 100)::INTEGER + 1,
    CASE (random() * 3)::INTEGER
        WHEN 0 THEN 'North'
        WHEN 1 THEN 'South'
        WHEN 2 THEN 'East'
        ELSE 'West'
    END,
    DATE '2023-01-01' + (random() * 365)::INTEGER,
    (random() * 1000)::DECIMAL(10, 2) + 10
FROM generate_series(1, 50000);

-- Query with multi-level pruning
EXPLAIN (ANALYZE)
SELECT * FROM sales 
WHERE sale_date BETWEEN '2023-06-01' AND '2023-06-30'
  AND region = 'North';
-- Only scans sales_2023_north partition

-- ============================================
-- PARTITION MANAGEMENT
-- ============================================

-- Add new partition
CREATE TABLE orders_2024_q2 PARTITION OF orders
    FOR VALUES FROM ('2024-04-01') TO ('2024-07-01');

-- Detach partition (for maintenance)
ALTER TABLE orders DETACH PARTITION orders_2023_q1;

-- Perform maintenance on detached partition
VACUUM FULL orders_2023_q1;
REINDEX TABLE orders_2023_q1;

-- Reattach partition
ALTER TABLE orders ATTACH PARTITION orders_2023_q1
    FOR VALUES FROM ('2023-01-01') TO ('2023-04-01');

-- Drop old partition
DROP TABLE IF EXISTS orders_2022_q1;

-- ============================================
-- PARTITION STATISTICS
-- ============================================

-- View all partitions
SELECT 
    schemaname,
    tablename,
    pg_size_pretty(pg_total_relation_size(schemaname||'.'||tablename)) AS total_size,
    pg_size_pretty(pg_relation_size(schemaname||'.'||tablename)) AS table_size
FROM pg_tables
WHERE tablename LIKE 'orders_%'
ORDER BY tablename;

-- Count rows per partition
SELECT 
    'orders_2023_q1' AS partition,
    COUNT(*) AS row_count
FROM orders_2023_q1
UNION ALL
SELECT 'orders_2023_q2', COUNT(*) FROM orders_2023_q2
UNION ALL
SELECT 'orders_2023_q3', COUNT(*) FROM orders_2023_q3
UNION ALL
SELECT 'orders_2023_q4', COUNT(*) FROM orders_2023_q4
UNION ALL
SELECT 'orders_2024_q1', COUNT(*) FROM orders_2024_q1;

-- ============================================
-- PARTITION PRUNING EXAMPLES
-- ============================================

-- Good: Partition key in WHERE clause
EXPLAIN (ANALYZE)
SELECT COUNT(*) FROM orders 
WHERE order_date >= '2023-07-01' AND order_date < '2023-10-01';
-- Prunes to orders_2023_q3

-- Good: Partition key with exact match
EXPLAIN (ANALYZE)
SELECT * FROM users WHERE country = 'US';
-- Prunes to users_us

-- Bad: No partition key in WHERE
EXPLAIN (ANALYZE)
SELECT COUNT(*) FROM orders WHERE status = 'completed';
-- Scans all partitions

-- Bad: Function on partition key
EXPLAIN (ANALYZE)
SELECT * FROM orders WHERE EXTRACT(YEAR FROM order_date) = 2023;
-- Cannot prune, scans all partitions

-- ============================================
-- AUTOMATIC PARTITION CREATION
-- ============================================

-- Function to create partitions automatically
CREATE OR REPLACE FUNCTION create_partition_if_not_exists(
    parent_table TEXT,
    partition_name TEXT,
    start_date DATE,
    end_date DATE
) RETURNS VOID AS $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_class WHERE relname = partition_name
    ) THEN
        EXECUTE format(
            'CREATE TABLE %I PARTITION OF %I FOR VALUES FROM (%L) TO (%L)',
            partition_name, parent_table, start_date, end_date
        );
        RAISE NOTICE 'Created partition: %', partition_name;
    END IF;
END;
$$ LANGUAGE plpgsql;

-- Create partitions for next 4 quarters
SELECT create_partition_if_not_exists(
    'orders',
    'orders_2024_q2',
    '2024-04-01'::DATE,
    '2024-07-01'::DATE
);

-- ============================================
-- PERFORMANCE COMPARISON
-- ============================================

-- Create non-partitioned table for comparison
CREATE TABLE orders_non_partitioned AS
SELECT * FROM orders;

-- Query on partitioned table
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM orders 
WHERE order_date BETWEEN '2023-04-01' AND '2023-06-30';

-- Query on non-partitioned table
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM orders_non_partitioned 
WHERE order_date BETWEEN '2023-04-01' AND '2023-06-30';

-- ============================================
-- CLEANUP
-- ============================================

-- DROP TABLE IF EXISTS orders CASCADE;
-- DROP TABLE IF EXISTS users CASCADE;
-- DROP TABLE IF EXISTS events CASCADE;
-- DROP TABLE IF EXISTS sales CASCADE;
-- DROP TABLE IF EXISTS orders_non_partitioned CASCADE;
-- DROP FUNCTION IF EXISTS create_partition_if_not_exists CASCADE;
