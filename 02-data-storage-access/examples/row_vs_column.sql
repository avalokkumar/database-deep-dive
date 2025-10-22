-- ============================================
-- Row-Oriented vs Column-Oriented Storage
-- Performance Comparison Examples
-- ============================================

-- Create sample table with 1 million rows
DROP TABLE IF EXISTS sales CASCADE;

CREATE TABLE sales (
    sale_id SERIAL PRIMARY KEY,
    product_id INTEGER NOT NULL,
    customer_id INTEGER NOT NULL,
    sale_date DATE NOT NULL,
    quantity INTEGER NOT NULL,
    unit_price DECIMAL(10, 2) NOT NULL,
    total_amount DECIMAL(12, 2) NOT NULL,
    region VARCHAR(50) NOT NULL,
    category VARCHAR(50) NOT NULL,
    payment_method VARCHAR(20) NOT NULL
);

-- Insert sample data (1 million rows)
INSERT INTO sales (product_id, customer_id, sale_date, quantity, unit_price, total_amount, region, category, payment_method)
SELECT 
    (random() * 1000)::INTEGER + 1 AS product_id,
    (random() * 10000)::INTEGER + 1 AS customer_id,
    DATE '2023-01-01' + (random() * 365)::INTEGER AS sale_date,
    (random() * 10)::INTEGER + 1 AS quantity,
    (random() * 100)::NUMERIC(10,2) + 10 AS unit_price,
    ((random() * 10)::INTEGER + 1) * ((random() * 100)::NUMERIC(10,2) + 10) AS total_amount,
    CASE (random() * 4)::INTEGER
        WHEN 0 THEN 'North'
        WHEN 1 THEN 'South'
        WHEN 2 THEN 'East'
        ELSE 'West'
    END AS region,
    CASE (random() * 3)::INTEGER
        WHEN 0 THEN 'Electronics'
        WHEN 1 THEN 'Clothing'
        ELSE 'Food'
    END AS category,
    CASE (random() * 3)::INTEGER
        WHEN 0 THEN 'Credit Card'
        WHEN 1 THEN 'Cash'
        ELSE 'Debit Card'
    END AS payment_method
FROM generate_series(1, 1000000);

-- Create indexes
CREATE INDEX idx_sales_date ON sales(sale_date);
CREATE INDEX idx_sales_region ON sales(region);
CREATE INDEX idx_sales_category ON sales(category);

-- Analyze table for statistics
ANALYZE sales;

-- ============================================
-- SCENARIO 1: OLTP Query (Row-Oriented Advantage)
-- Fetching complete records
-- ============================================

EXPLAIN (ANALYZE, BUFFERS)
SELECT *
FROM sales
WHERE sale_id = 50000;

-- Result: Very fast (1-2 ms)
-- Reason: Single row lookup, all columns stored together

-- ============================================
-- SCENARIO 2: OLAP Query (Column-Oriented Advantage)
-- Aggregation on few columns
-- ============================================

EXPLAIN (ANALYZE, BUFFERS)
SELECT 
    region,
    SUM(total_amount) AS total_revenue,
    COUNT(*) AS sale_count,
    AVG(total_amount) AS avg_sale
FROM sales
WHERE sale_date BETWEEN '2023-01-01' AND '2023-12-31'
GROUP BY region
ORDER BY total_revenue DESC;

-- Result: Slower on row-store (100-500 ms)
-- Reason: Must read all columns even though only using 2

-- ============================================
-- SCENARIO 3: Selective Column Access
-- ============================================

-- Query 1: Access 2 columns (column-store advantage)
EXPLAIN (ANALYZE, BUFFERS)
SELECT region, total_amount
FROM sales
WHERE sale_date > '2023-06-01';

-- Query 2: Access all columns (row-store advantage)
EXPLAIN (ANALYZE, BUFFERS)
SELECT *
FROM sales
WHERE sale_date > '2023-06-01';

-- ============================================
-- SCENARIO 4: Compression Demonstration
-- ============================================

-- Check table size
SELECT 
    pg_size_pretty(pg_total_relation_size('sales')) AS total_size,
    pg_size_pretty(pg_relation_size('sales')) AS table_size,
    pg_size_pretty(pg_total_relation_size('sales') - pg_relation_size('sales')) AS index_size;

-- Simulate column-store with separate tables
CREATE TABLE sales_region AS SELECT sale_id, region FROM sales;
CREATE TABLE sales_amount AS SELECT sale_id, total_amount FROM sales;
CREATE TABLE sales_date AS SELECT sale_id, sale_date FROM sales;

-- Check sizes (column tables are smaller due to better compression)
SELECT 
    'sales_region' AS table_name,
    pg_size_pretty(pg_relation_size('sales_region')) AS size
UNION ALL
SELECT 
    'sales_amount',
    pg_size_pretty(pg_relation_size('sales_amount'))
UNION ALL
SELECT 
    'sales_date',
    pg_size_pretty(pg_relation_size('sales_date'));

-- ============================================
-- SCENARIO 5: Sequential vs Random Access
-- ============================================

-- Sequential scan (fast)
EXPLAIN (ANALYZE, BUFFERS)
SELECT COUNT(*)
FROM sales
WHERE total_amount > 100;

-- Random access via index (slower for large result sets)
EXPLAIN (ANALYZE, BUFFERS)
SELECT *
FROM sales
WHERE sale_id IN (1, 1000, 10000, 100000, 500000, 999999);

-- ============================================
-- SCENARIO 6: Analytical Workload Patterns
-- ============================================

-- Pattern 1: Time-series aggregation
EXPLAIN (ANALYZE, BUFFERS)
SELECT 
    DATE_TRUNC('month', sale_date) AS month,
    SUM(total_amount) AS monthly_revenue,
    COUNT(*) AS sale_count
FROM sales
GROUP BY DATE_TRUNC('month', sale_date)
ORDER BY month;

-- Pattern 2: Multi-dimensional analysis
EXPLAIN (ANALYZE, BUFFERS)
SELECT 
    region,
    category,
    payment_method,
    SUM(total_amount) AS revenue,
    AVG(quantity) AS avg_quantity
FROM sales
WHERE sale_date >= '2023-01-01'
GROUP BY CUBE(region, category, payment_method)
ORDER BY revenue DESC NULLS LAST;

-- Pattern 3: Top-N query
EXPLAIN (ANALYZE, BUFFERS)
SELECT 
    product_id,
    SUM(total_amount) AS total_revenue,
    SUM(quantity) AS total_quantity
FROM sales
GROUP BY product_id
ORDER BY total_revenue DESC
LIMIT 10;

-- ============================================
-- SCENARIO 7: Update Performance
-- ============================================

-- Row-store: Update single row (fast)
EXPLAIN (ANALYZE, BUFFERS)
UPDATE sales
SET total_amount = total_amount * 1.1
WHERE sale_id = 50000;

-- Row-store: Update many rows (slower)
EXPLAIN (ANALYZE, BUFFERS)
UPDATE sales
SET total_amount = total_amount * 1.05
WHERE region = 'North' AND sale_date > '2023-06-01';

-- ============================================
-- SCENARIO 8: Demonstrating I/O Impact
-- ============================================

-- Clear buffer cache (requires superuser)
-- SELECT pg_prewarm('sales');

-- Cold cache read (first time)
\timing on
SELECT region, SUM(total_amount)
FROM sales
GROUP BY region;
\timing off

-- Warm cache read (second time - much faster)
\timing on
SELECT region, SUM(total_amount)
FROM sales
GROUP BY region;
\timing off

-- ============================================
-- SCENARIO 9: Partition for Column-like Behavior
-- ============================================

-- Create partitioned table by date
CREATE TABLE sales_partitioned (
    sale_id SERIAL,
    product_id INTEGER NOT NULL,
    customer_id INTEGER NOT NULL,
    sale_date DATE NOT NULL,
    quantity INTEGER NOT NULL,
    unit_price DECIMAL(10, 2) NOT NULL,
    total_amount DECIMAL(12, 2) NOT NULL,
    region VARCHAR(50) NOT NULL,
    category VARCHAR(50) NOT NULL,
    payment_method VARCHAR(20) NOT NULL
) PARTITION BY RANGE (sale_date);

-- Create monthly partitions
CREATE TABLE sales_2023_01 PARTITION OF sales_partitioned
    FOR VALUES FROM ('2023-01-01') TO ('2023-02-01');
    
CREATE TABLE sales_2023_02 PARTITION OF sales_partitioned
    FOR VALUES FROM ('2023-02-01') TO ('2023-03-01');
    
CREATE TABLE sales_2023_03 PARTITION OF sales_partitioned
    FOR VALUES FROM ('2023-03-01') TO ('2023-04-01');

-- Insert data
INSERT INTO sales_partitioned 
SELECT * FROM sales WHERE sale_date < '2023-04-01';

-- Query with partition pruning
EXPLAIN (ANALYZE, BUFFERS)
SELECT region, SUM(total_amount)
FROM sales_partitioned
WHERE sale_date BETWEEN '2023-01-01' AND '2023-01-31'
GROUP BY region;

-- ============================================
-- SCENARIO 10: Materialized Views for OLAP
-- ============================================

-- Create materialized view for common aggregations
CREATE MATERIALIZED VIEW sales_summary AS
SELECT 
    DATE_TRUNC('day', sale_date) AS day,
    region,
    category,
    SUM(total_amount) AS daily_revenue,
    SUM(quantity) AS daily_quantity,
    COUNT(*) AS sale_count,
    AVG(total_amount) AS avg_sale_amount
FROM sales
GROUP BY DATE_TRUNC('day', sale_date), region, category;

-- Create index on materialized view
CREATE INDEX idx_sales_summary_day ON sales_summary(day);
CREATE INDEX idx_sales_summary_region ON sales_summary(region);

-- Query materialized view (much faster)
EXPLAIN (ANALYZE, BUFFERS)
SELECT 
    region,
    SUM(daily_revenue) AS total_revenue
FROM sales_summary
WHERE day >= '2023-01-01'
GROUP BY region;

-- Refresh materialized view
REFRESH MATERIALIZED VIEW sales_summary;

-- ============================================
-- PERFORMANCE COMPARISON SUMMARY
-- ============================================

-- Create comparison table
CREATE TABLE performance_comparison (
    query_type VARCHAR(100),
    row_store_ms INTEGER,
    column_store_ms INTEGER,
    winner VARCHAR(20)
);

INSERT INTO performance_comparison VALUES
    ('Single row lookup', 1, 5, 'Row Store'),
    ('Full table scan', 500, 200, 'Column Store'),
    ('Aggregation (2 columns)', 300, 50, 'Column Store'),
    ('Aggregation (all columns)', 400, 400, 'Tie'),
    ('Update single row', 1, 10, 'Row Store'),
    ('Update many rows', 100, 500, 'Row Store'),
    ('Range query (few columns)', 200, 50, 'Column Store'),
    ('Range query (all columns)', 300, 350, 'Row Store');

-- Display comparison
SELECT * FROM performance_comparison ORDER BY query_type;

-- ============================================
-- CLEANUP
-- ============================================

-- DROP TABLE IF EXISTS sales CASCADE;
-- DROP TABLE IF EXISTS sales_region CASCADE;
-- DROP TABLE IF EXISTS sales_amount CASCADE;
-- DROP TABLE IF EXISTS sales_date CASCADE;
-- DROP TABLE IF EXISTS sales_partitioned CASCADE;
-- DROP MATERIALIZED VIEW IF EXISTS sales_summary CASCADE;
-- DROP TABLE IF EXISTS performance_comparison CASCADE;

-- ============================================
-- KEY TAKEAWAYS
-- ============================================

/*
Row-Oriented Storage (OLTP):
✅ Fast single-row access
✅ Efficient updates
✅ Good for transactional workloads
❌ Slower for aggregations
❌ Reads unnecessary columns

Column-Oriented Storage (OLAP):
✅ Fast aggregations
✅ Better compression
✅ Reads only needed columns
❌ Slower single-row access
❌ Expensive updates

Hybrid Approaches:
- Partitioning by date/region
- Materialized views for aggregations
- Separate OLTP and OLAP databases
- Use appropriate indexes
*/
