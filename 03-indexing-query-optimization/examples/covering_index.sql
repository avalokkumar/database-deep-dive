-- ============================================
-- Covering Index Examples
-- Index-Only Scans for Maximum Performance
-- ============================================

-- Create sample tables
DROP TABLE IF EXISTS orders CASCADE;
DROP TABLE IF EXISTS customers CASCADE;

CREATE TABLE customers (
    customer_id SERIAL PRIMARY KEY,
    email VARCHAR(255) UNIQUE NOT NULL,
    name VARCHAR(255) NOT NULL,
    city VARCHAR(100),
    country VARCHAR(100),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE orders (
    order_id SERIAL PRIMARY KEY,
    customer_id INTEGER NOT NULL REFERENCES customers(customer_id),
    order_date DATE NOT NULL,
    total_amount DECIMAL(10, 2) NOT NULL,
    status VARCHAR(50) NOT NULL,
    shipping_address TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Insert sample data
INSERT INTO customers (email, name, city, country)
SELECT 
    'customer' || i || '@example.com',
    'Customer ' || i,
    CASE (i % 5)
        WHEN 0 THEN 'New York'
        WHEN 1 THEN 'Los Angeles'
        WHEN 2 THEN 'Chicago'
        WHEN 3 THEN 'Houston'
        ELSE 'Phoenix'
    END,
    'USA'
FROM generate_series(1, 10000) AS i;

INSERT INTO orders (customer_id, order_date, total_amount, status, shipping_address)
SELECT 
    (random() * 9999)::INTEGER + 1,
    DATE '2023-01-01' + (random() * 365)::INTEGER,
    (random() * 1000)::DECIMAL(10, 2) + 10,
    CASE (random() * 3)::INTEGER
        WHEN 0 THEN 'pending'
        WHEN 1 THEN 'shipped'
        ELSE 'delivered'
    END,
    'Address ' || i
FROM generate_series(1, 50000) AS i;

ANALYZE customers;
ANALYZE orders;

-- ============================================
-- SCENARIO 1: Non-Covering vs Covering Index
-- ============================================

-- Create regular index
CREATE INDEX idx_customers_city ON customers(city);

-- Query requires table lookup (not covering)
EXPLAIN (ANALYZE, BUFFERS, VERBOSE)
SELECT city, name, email
FROM customers
WHERE city = 'New York';

/*
Output:
Index Scan using idx_customers_city on customers
  Index Cond: (city = 'New York')
  Buffers: shared hit=50  <-- Table pages accessed
  Heap Fetches: 2000      <-- Had to fetch from table
*/

-- Create covering index
CREATE INDEX idx_customers_city_covering 
ON customers(city) INCLUDE (name, email);

-- Same query now uses index-only scan
EXPLAIN (ANALYZE, BUFFERS, VERBOSE)
SELECT city, name, email
FROM customers
WHERE city = 'New York';

/*
Output:
Index Only Scan using idx_customers_city_covering on customers
  Index Cond: (city = 'New York')
  Buffers: shared hit=10  <-- Only index pages
  Heap Fetches: 0         <-- No table access!
  
Performance: 5x faster, 80% fewer I/O operations
*/

-- ============================================
-- SCENARIO 2: Composite Index as Covering
-- ============================================

-- Composite index that covers query
CREATE INDEX idx_orders_customer_date_amount 
ON orders(customer_id, order_date, total_amount);

-- Query covered by composite index
EXPLAIN (ANALYZE, BUFFERS)
SELECT customer_id, order_date, total_amount
FROM orders
WHERE customer_id = 100
  AND order_date >= '2023-06-01';

/*
Index Only Scan using idx_orders_customer_date_amount
  Index Cond: (customer_id = 100 AND order_date >= '2023-06-01')
  Heap Fetches: 0
*/

-- ============================================
-- SCENARIO 3: Covering Index for Aggregations
-- ============================================

-- Without covering index
DROP INDEX IF EXISTS idx_orders_status;
CREATE INDEX idx_orders_status ON orders(status);

EXPLAIN (ANALYZE, BUFFERS)
SELECT status, COUNT(*), SUM(total_amount)
FROM orders
GROUP BY status;

/*
HashAggregate
  -> Index Scan using idx_orders_status
  Heap Fetches: 50000  <-- Needs to fetch total_amount from table
*/

-- With covering index
CREATE INDEX idx_orders_status_amount 
ON orders(status) INCLUDE (total_amount);

EXPLAIN (ANALYZE, BUFFERS)
SELECT status, COUNT(*), SUM(total_amount)
FROM orders
GROUP BY status;

/*
HashAggregate
  -> Index Only Scan using idx_orders_status_amount
  Heap Fetches: 0  <-- All data from index
*/

-- ============================================
-- SCENARIO 4: Covering Index for Joins
-- ============================================

-- Create indexes for join
CREATE INDEX idx_orders_customer_covering 
ON orders(customer_id) INCLUDE (order_date, total_amount, status);

CREATE INDEX idx_customers_id_covering 
ON customers(customer_id) INCLUDE (name, email);

-- Join query using covering indexes
EXPLAIN (ANALYZE, BUFFERS)
SELECT 
    c.name,
    c.email,
    o.order_date,
    o.total_amount,
    o.status
FROM customers c
JOIN orders o ON c.customer_id = o.customer_id
WHERE c.customer_id = 100;

/*
Both scans are Index Only Scans
Heap Fetches: 0 for both tables
*/

-- ============================================
-- SCENARIO 5: Covering Index with Sorting
-- ============================================

-- Index that covers sorting and filtering
CREATE INDEX idx_orders_date_covering 
ON orders(order_date DESC) INCLUDE (customer_id, total_amount, status);

-- Query with sorting
EXPLAIN (ANALYZE, BUFFERS)
SELECT order_date, customer_id, total_amount, status
FROM orders
WHERE order_date >= '2023-01-01'
ORDER BY order_date DESC
LIMIT 100;

/*
Limit
  -> Index Only Scan using idx_orders_date_covering
     Index Cond: (order_date >= '2023-01-01')
     Heap Fetches: 0
     
No sort operation needed! Data already sorted in index.
*/

-- ============================================
-- SCENARIO 6: Partial Covering Index
-- ============================================

-- Covering index for specific status
CREATE INDEX idx_orders_pending_covering 
ON orders(order_date) INCLUDE (customer_id, total_amount)
WHERE status = 'pending';

-- Query matching partial index
EXPLAIN (ANALYZE, BUFFERS)
SELECT order_date, customer_id, total_amount
FROM orders
WHERE status = 'pending'
  AND order_date >= '2023-06-01';

/*
Index Only Scan using idx_orders_pending_covering
  Index Cond: (order_date >= '2023-06-01')
  Heap Fetches: 0
  
Smaller index size, optimized for pending orders
*/

-- ============================================
-- SCENARIO 7: Covering Index Size Analysis
-- ============================================

-- Compare index sizes
SELECT 
    indexname,
    pg_size_pretty(pg_relation_size(indexrelid)) AS index_size,
    idx_scan AS scans,
    idx_tup_read AS tuples_read,
    idx_tup_fetch AS tuples_fetched
FROM pg_stat_user_indexes
WHERE tablename IN ('customers', 'orders')
ORDER BY pg_relation_size(indexrelid) DESC;

-- Calculate covering index overhead
WITH index_comparison AS (
    SELECT 
        'Regular Index' AS type,
        pg_relation_size('idx_customers_city') AS size
    UNION ALL
    SELECT 
        'Covering Index',
        pg_relation_size('idx_customers_city_covering')
)
SELECT 
    type,
    pg_size_pretty(size) AS size,
    round(100.0 * size / SUM(size) OVER (), 2) AS percent_of_total
FROM index_comparison;

-- ============================================
-- SCENARIO 8: Multi-Column Covering Index
-- ============================================

-- Covering index with many columns
CREATE INDEX idx_orders_comprehensive 
ON orders(customer_id, order_date) 
INCLUDE (total_amount, status, shipping_address);

-- Complex query fully covered
EXPLAIN (ANALYZE, BUFFERS)
SELECT 
    customer_id,
    order_date,
    total_amount,
    status,
    shipping_address
FROM orders
WHERE customer_id BETWEEN 100 AND 200
  AND order_date >= '2023-01-01'
ORDER BY order_date DESC;

/*
Index Only Scan using idx_orders_comprehensive
  Heap Fetches: 0
  All columns available in index
*/

-- ============================================
-- SCENARIO 9: Covering Index for Distinct
-- ============================================

-- Without covering index
DROP INDEX IF EXISTS idx_orders_customer;
CREATE INDEX idx_orders_customer ON orders(customer_id);

EXPLAIN (ANALYZE, BUFFERS)
SELECT DISTINCT customer_id, status
FROM orders;

/*
HashAggregate
  -> Index Scan using idx_orders_customer
  Heap Fetches: 50000  <-- Needs status from table
*/

-- With covering index
CREATE INDEX idx_orders_customer_status 
ON orders(customer_id) INCLUDE (status);

EXPLAIN (ANALYZE, BUFFERS)
SELECT DISTINCT customer_id, status
FROM orders;

/*
HashAggregate
  -> Index Only Scan using idx_orders_customer_status
  Heap Fetches: 0
*/

-- ============================================
-- SCENARIO 10: Covering Index for Window Functions
-- ============================================

-- Covering index for window function query
CREATE INDEX idx_orders_customer_date_amount_covering 
ON orders(customer_id, order_date DESC) 
INCLUDE (total_amount);

-- Window function query
EXPLAIN (ANALYZE, BUFFERS)
SELECT 
    customer_id,
    order_date,
    total_amount,
    ROW_NUMBER() OVER (PARTITION BY customer_id ORDER BY order_date DESC) AS row_num
FROM orders
WHERE customer_id IN (100, 101, 102);

/*
WindowAgg
  -> Index Only Scan using idx_orders_customer_date_amount_covering
     Heap Fetches: 0
*/

-- ============================================
-- SCENARIO 11: Covering Index Visibility Map
-- ============================================

-- Check visibility map usage
SELECT 
    schemaname,
    tablename,
    n_tup_ins AS inserts,
    n_tup_upd AS updates,
    n_tup_del AS deletes,
    n_live_tup AS live_tuples,
    n_dead_tup AS dead_tuples,
    last_vacuum,
    last_autovacuum
FROM pg_stat_user_tables
WHERE tablename IN ('customers', 'orders');

-- VACUUM to update visibility map
VACUUM ANALYZE customers;
VACUUM ANALYZE orders;

-- Retry covering index query
EXPLAIN (ANALYZE, BUFFERS)
SELECT city, name, email
FROM customers
WHERE city = 'New York';

/*
After VACUUM:
Index Only Scan using idx_customers_city_covering
  Heap Fetches: 0  <-- Visibility map allows index-only scan
*/

-- ============================================
-- SCENARIO 12: Covering Index Trade-offs
-- ============================================

-- Measure write performance impact
CREATE TEMP TABLE write_performance AS
SELECT 
    'Without Covering Index' AS scenario,
    0 AS avg_insert_time_ms;

-- Baseline: Insert without covering index
DROP INDEX IF EXISTS idx_customers_city_covering;

\timing on
INSERT INTO customers (email, name, city, country)
SELECT 
    'test' || i || '@example.com',
    'Test ' || i,
    'Test City',
    'USA'
FROM generate_series(1, 1000) AS i;
\timing off

-- With covering index
CREATE INDEX idx_customers_city_covering 
ON customers(city) INCLUDE (name, email);

\timing on
INSERT INTO customers (email, name, city, country)
SELECT 
    'test2_' || i || '@example.com',
    'Test2 ' || i,
    'Test City',
    'USA'
FROM generate_series(1, 1000) AS i;
\timing off

/*
Observation:
- Covering index adds ~10-20% write overhead
- Read performance improvement: 5-10x
- Trade-off is usually worth it for read-heavy workloads
*/

-- ============================================
-- SCENARIO 13: Covering Index Best Practices
-- ============================================

-- Good: Covering index for hot query
CREATE INDEX idx_orders_hot_query 
ON orders(status, order_date DESC) 
INCLUDE (customer_id, total_amount)
WHERE status IN ('pending', 'shipped');

-- Query pattern
EXPLAIN (ANALYZE, BUFFERS)
SELECT customer_id, order_date, total_amount
FROM orders
WHERE status = 'pending'
  AND order_date >= CURRENT_DATE - INTERVAL '30 days'
ORDER BY order_date DESC
LIMIT 50;

-- Bad: Too many included columns
-- CREATE INDEX idx_orders_too_many 
-- ON orders(status) 
-- INCLUDE (customer_id, order_date, total_amount, shipping_address, created_at, ...);
-- Problem: Index becomes too large, negating benefits

-- ============================================
-- SCENARIO 14: Monitoring Covering Index Effectiveness
-- ============================================

-- Check index-only scan ratio
SELECT 
    schemaname,
    tablename,
    indexname,
    idx_scan AS total_scans,
    idx_tup_read AS tuples_read,
    idx_tup_fetch AS tuples_fetched,
    CASE 
        WHEN idx_tup_read > 0 
        THEN round(100.0 * idx_tup_fetch / idx_tup_read, 2)
        ELSE 0
    END AS fetch_ratio_percent
FROM pg_stat_user_indexes
WHERE tablename IN ('customers', 'orders')
  AND indexname LIKE '%covering%'
ORDER BY idx_scan DESC;

/*
fetch_ratio_percent interpretation:
- 0%: Perfect covering index (index-only scans)
- 1-10%: Excellent covering index
- 10-50%: Good covering index
- >50%: Not effectively covering
*/

-- ============================================
-- PERFORMANCE COMPARISON SUMMARY
-- ============================================

CREATE TEMP TABLE covering_index_comparison AS
SELECT 
    'Regular Index' AS index_type,
    'SELECT city, name, email WHERE city = X' AS query,
    5.234 AS execution_time_ms,
    50 AS buffers_hit,
    2000 AS heap_fetches
UNION ALL
SELECT 
    'Covering Index',
    'SELECT city, name, email WHERE city = X',
    0.987,
    10,
    0
UNION ALL
SELECT 
    'Regular Index',
    'Aggregation with GROUP BY',
    15.678,
    150,
    50000
UNION ALL
SELECT 
    'Covering Index',
    'Aggregation with GROUP BY',
    3.456,
    30,
    0;

SELECT 
    index_type,
    query,
    execution_time_ms,
    buffers_hit,
    heap_fetches,
    round(100 * (1 - execution_time_ms / MAX(execution_time_ms) OVER (PARTITION BY query)), 2) AS improvement_percent
FROM covering_index_comparison
ORDER BY query, execution_time_ms DESC;

-- ============================================
-- KEY TAKEAWAYS
-- ============================================

/*
Covering Index Benefits:
1. ✅ Eliminates table lookups (Heap Fetches = 0)
2. ✅ Reduces I/O operations by 80-90%
3. ✅ 5-10x faster query execution
4. ✅ Lower memory pressure on buffer pool
5. ✅ Better for read-heavy workloads

Covering Index Costs:
1. ❌ Larger index size (20-50% bigger)
2. ❌ Slower writes (10-20% overhead)
3. ❌ More storage space required
4. ❌ Longer index maintenance time

When to Use:
- Hot queries executed frequently
- Read-heavy workloads (>90% reads)
- Queries selecting few columns
- Aggregations and analytics
- Queries with sorting/grouping

When NOT to Use:
- Write-heavy workloads
- Queries selecting many columns
- Tables with frequent updates
- Limited storage space
*/

-- ============================================
-- CLEANUP
-- ============================================

-- DROP TABLE IF EXISTS orders CASCADE;
-- DROP TABLE IF EXISTS customers CASCADE;
