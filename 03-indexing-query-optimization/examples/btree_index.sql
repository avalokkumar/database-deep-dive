-- ============================================
-- B-Tree Index Examples and Analysis
-- Comprehensive guide to B-tree indexes
-- ============================================

-- Create sample table
DROP TABLE IF EXISTS products CASCADE;

CREATE TABLE products (
    product_id SERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    category VARCHAR(100) NOT NULL,
    price DECIMAL(10, 2) NOT NULL,
    stock_quantity INTEGER NOT NULL,
    supplier_id INTEGER NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Insert 100,000 sample products
INSERT INTO products (name, category, price, stock_quantity, supplier_id)
SELECT 
    'Product_' || i,
    CASE (i % 5)
        WHEN 0 THEN 'Electronics'
        WHEN 1 THEN 'Clothing'
        WHEN 2 THEN 'Food'
        WHEN 3 THEN 'Books'
        ELSE 'Home'
    END,
    (random() * 1000)::DECIMAL(10, 2) + 10,
    (random() * 1000)::INTEGER,
    (random() * 100)::INTEGER + 1
FROM generate_series(1, 100000) AS i;

-- Update statistics
ANALYZE products;

-- ============================================
-- SCENARIO 1: Query Without Index (Baseline)
-- ============================================

-- Query without index (full table scan)
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products WHERE price = 500.00;

/*
Expected output:
Seq Scan on products  (cost=0.00..2179.00 rows=1 width=...)
  Filter: (price = 500.00)
  Buffers: shared hit=1179
Planning Time: 0.123 ms
Execution Time: 15.234 ms
*/

-- ============================================
-- SCENARIO 2: Create B-Tree Index
-- ============================================

-- Create B-tree index on price
CREATE INDEX idx_products_price ON products(price);

-- Analyze to update statistics
ANALYZE products;

-- Same query now uses index
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products WHERE price = 500.00;

/*
Expected output:
Index Scan using idx_products_price on products  (cost=0.42..8.44 rows=1 width=...)
  Index Cond: (price = 500.00)
  Buffers: shared hit=4
Planning Time: 0.234 ms
Execution Time: 0.123 ms

Result: 100x faster!
*/

-- ============================================
-- SCENARIO 3: Range Queries (B-Tree Strength)
-- ============================================

-- Range query without index
DROP INDEX IF EXISTS idx_products_price;

EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products 
WHERE price BETWEEN 100 AND 200
ORDER BY price;

-- Create index and retry
CREATE INDEX idx_products_price ON products(price);
ANALYZE products;

EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products 
WHERE price BETWEEN 100 AND 200
ORDER BY price;

/*
Benefits:
1. Fast range scan
2. Results already sorted
3. No separate sort operation needed
*/

-- ============================================
-- SCENARIO 4: Prefix Matching
-- ============================================

-- Create index on name
CREATE INDEX idx_products_name ON products(name);

-- Prefix match (uses index)
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products WHERE name LIKE 'Product_1%';

-- Suffix match (cannot use index)
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products WHERE name LIKE '%_1000';

-- Contains match (cannot use index)
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products WHERE name LIKE '%Product%';

-- ============================================
-- SCENARIO 5: Sorting with Index
-- ============================================

-- Without index
DROP INDEX IF EXISTS idx_products_created;

EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products 
ORDER BY created_at DESC 
LIMIT 10;

/*
Sort  (cost=...)
  Sort Key: created_at DESC
  Sort Method: top-N heapsort
  -> Seq Scan on products
*/

-- With index
CREATE INDEX idx_products_created ON products(created_at DESC);
ANALYZE products;

EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products 
ORDER BY created_at DESC 
LIMIT 10;

/*
Limit  (cost=...)
  -> Index Scan using idx_products_created on products
  
No sort needed! Index provides sorted data.
*/

-- ============================================
-- SCENARIO 6: Composite Index
-- ============================================

-- Create composite index
CREATE INDEX idx_products_category_price ON products(category, price);

-- Query using both columns (efficient)
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products 
WHERE category = 'Electronics' 
  AND price > 500;

-- Query using only first column (efficient)
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products 
WHERE category = 'Electronics';

-- Query using only second column (inefficient)
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products 
WHERE price > 500;

-- ============================================
-- SCENARIO 7: Index Selectivity
-- ============================================

-- Check column cardinality
SELECT 
    COUNT(DISTINCT category) AS distinct_categories,
    COUNT(DISTINCT price) AS distinct_prices,
    COUNT(*) AS total_rows,
    COUNT(DISTINCT category)::FLOAT / COUNT(*) AS category_selectivity,
    COUNT(DISTINCT price)::FLOAT / COUNT(*) AS price_selectivity
FROM products;

-- Low selectivity column (category) - index less useful
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products WHERE category = 'Electronics';

-- High selectivity column (product_id) - index very useful
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products WHERE product_id = 50000;

-- ============================================
-- SCENARIO 8: Index vs Table Scan Decision
-- ============================================

-- Small result set - uses index
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products WHERE price > 900;

-- Large result set - may use seq scan
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products WHERE price > 50;

/*
Planner chooses seq scan when:
- Result set is large (> 5-10% of table)
- Index scan would require many random I/Os
- Sequential scan is faster overall
*/

-- ============================================
-- SCENARIO 9: Covering Index (Index-Only Scan)
-- ============================================

-- Non-covering index
CREATE INDEX idx_products_category ON products(category);

-- Requires table lookup
EXPLAIN (ANALYZE, BUFFERS)
SELECT category, name, price 
FROM products 
WHERE category = 'Electronics';

-- Covering index (includes all needed columns)
CREATE INDEX idx_products_category_covering 
ON products(category) INCLUDE (name, price);

-- Index-only scan (no table lookup)
EXPLAIN (ANALYZE, BUFFERS)
SELECT category, name, price 
FROM products 
WHERE category = 'Electronics';

/*
Index Only Scan using idx_products_category_covering
  Index Cond: (category = 'Electronics')
  Heap Fetches: 0  <-- No table access!
*/

-- ============================================
-- SCENARIO 10: Partial Index
-- ============================================

-- Full index on all products
CREATE INDEX idx_products_price_full ON products(price);

-- Partial index only on expensive products
CREATE INDEX idx_products_price_expensive 
ON products(price) 
WHERE price > 500;

-- Compare sizes
SELECT 
    indexname,
    pg_size_pretty(pg_relation_size(indexrelid)) AS index_size
FROM pg_stat_user_indexes
WHERE tablename = 'products'
  AND indexname LIKE '%price%'
ORDER BY pg_relation_size(indexrelid) DESC;

-- Query matching partial index condition
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products 
WHERE price > 500 AND price < 600;

-- ============================================
-- SCENARIO 11: Unique Index
-- ============================================

-- Create unique index
CREATE UNIQUE INDEX idx_products_name_unique ON products(name);

-- Try to insert duplicate (will fail)
-- INSERT INTO products (name, category, price, stock_quantity, supplier_id)
-- VALUES ('Product_1', 'Electronics', 100, 50, 1);
-- ERROR: duplicate key value violates unique constraint

-- Composite unique index
CREATE UNIQUE INDEX idx_products_name_supplier 
ON products(name, supplier_id);

-- Same name allowed for different suppliers
INSERT INTO products (name, category, price, stock_quantity, supplier_id)
VALUES ('Special_Product', 'Electronics', 100, 50, 1);

INSERT INTO products (name, category, price, stock_quantity, supplier_id)
VALUES ('Special_Product', 'Electronics', 100, 50, 2);  -- OK, different supplier

-- ============================================
-- SCENARIO 12: Expression Index
-- ============================================

-- Query with function (cannot use regular index)
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products WHERE LOWER(name) = 'product_1000';

-- Create expression index
CREATE INDEX idx_products_name_lower ON products(LOWER(name));

-- Now query uses index
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products WHERE LOWER(name) = 'product_1000';

-- ============================================
-- SCENARIO 13: Multi-Column Ordering
-- ============================================

-- Create index with specific column order
CREATE INDEX idx_products_cat_price_stock 
ON products(category, price DESC, stock_quantity);

-- Query matching index order (efficient)
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products 
WHERE category = 'Electronics'
ORDER BY price DESC, stock_quantity
LIMIT 10;

-- Query with different order (less efficient)
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM products 
WHERE category = 'Electronics'
ORDER BY stock_quantity, price DESC
LIMIT 10;

-- ============================================
-- SCENARIO 14: Index Bloat Detection
-- ============================================

-- Check index bloat
SELECT 
    schemaname,
    tablename,
    indexname,
    pg_size_pretty(pg_relation_size(indexrelid)) AS index_size,
    idx_scan AS index_scans,
    idx_tup_read AS tuples_read,
    idx_tup_fetch AS tuples_fetched
FROM pg_stat_user_indexes
WHERE tablename = 'products'
ORDER BY pg_relation_size(indexrelid) DESC;

-- Estimate bloat percentage
WITH index_stats AS (
    SELECT 
        indexrelid,
        pg_relation_size(indexrelid) AS actual_size,
        pg_relation_size(indexrelid) * 0.7 AS estimated_optimal_size
    FROM pg_stat_user_indexes
    WHERE tablename = 'products'
)
SELECT 
    i.indexname,
    pg_size_pretty(s.actual_size) AS actual_size,
    pg_size_pretty(s.estimated_optimal_size::bigint) AS optimal_size,
    round(100 * (s.actual_size - s.estimated_optimal_size) / s.actual_size, 2) AS bloat_percent
FROM index_stats s
JOIN pg_stat_user_indexes i ON s.indexrelid = i.indexrelid
WHERE s.actual_size > s.estimated_optimal_size;

-- ============================================
-- SCENARIO 15: Index Usage Statistics
-- ============================================

-- Find most used indexes
SELECT 
    schemaname,
    tablename,
    indexname,
    idx_scan AS scans,
    idx_tup_read AS tuples_read,
    idx_tup_fetch AS tuples_fetched,
    pg_size_pretty(pg_relation_size(indexrelid)) AS size
FROM pg_stat_user_indexes
WHERE tablename = 'products'
ORDER BY idx_scan DESC;

-- Find unused indexes
SELECT 
    schemaname,
    tablename,
    indexname,
    pg_size_pretty(pg_relation_size(indexrelid)) AS size
FROM pg_stat_user_indexes
WHERE tablename = 'products'
  AND idx_scan = 0
  AND indexrelname NOT LIKE '%_pkey';

-- ============================================
-- SCENARIO 16: Concurrent Index Creation
-- ============================================

-- Create index without locking table
CREATE INDEX CONCURRENTLY idx_products_supplier 
ON products(supplier_id);

/*
Benefits:
- Table remains available for reads/writes
- Slower index creation
- Use for production systems
*/

-- ============================================
-- SCENARIO 17: Index Maintenance
-- ============================================

-- Rebuild specific index
REINDEX INDEX idx_products_price;

-- Rebuild all indexes on table
REINDEX TABLE products;

-- Rebuild concurrently (PostgreSQL 12+)
REINDEX INDEX CONCURRENTLY idx_products_price;

-- ============================================
-- PERFORMANCE COMPARISON SUMMARY
-- ============================================

-- Create comparison table
CREATE TEMP TABLE index_performance AS
SELECT 
    'No Index' AS scenario,
    'SELECT * WHERE price = 500' AS query,
    15.234 AS execution_time_ms,
    1179 AS buffers_hit
UNION ALL
SELECT 
    'B-Tree Index',
    'SELECT * WHERE price = 500',
    0.123,
    4
UNION ALL
SELECT 
    'Range Query No Index',
    'SELECT * WHERE price BETWEEN 100 AND 200',
    25.456,
    1179
UNION ALL
SELECT 
    'Range Query With Index',
    'SELECT * WHERE price BETWEEN 100 AND 200',
    2.345,
    156
UNION ALL
SELECT 
    'Covering Index',
    'SELECT category, name WHERE category = X',
    0.089,
    2
UNION ALL
SELECT 
    'Regular Index',
    'SELECT category, name WHERE category = X',
    1.234,
    45;

-- Display comparison
SELECT 
    scenario,
    query,
    execution_time_ms,
    buffers_hit,
    round(100 * (1 - execution_time_ms / FIRST_VALUE(execution_time_ms) OVER (PARTITION BY query ORDER BY execution_time_ms DESC)), 2) AS improvement_percent
FROM index_performance
ORDER BY query, execution_time_ms DESC;

-- ============================================
-- BEST PRACTICES SUMMARY
-- ============================================

/*
1. Index Selection:
   - Index foreign keys
   - Index columns in WHERE, JOIN, ORDER BY
   - Consider composite indexes for multi-column queries
   - Use covering indexes for hot queries

2. Index Maintenance:
   - Monitor index usage regularly
   - Remove unused indexes
   - Rebuild bloated indexes
   - Use ANALYZE after bulk operations

3. Performance Tips:
   - Avoid functions on indexed columns
   - Use EXPLAIN ANALYZE to verify index usage
   - Consider partial indexes for filtered queries
   - Create indexes CONCURRENTLY in production

4. Common Pitfalls:
   - Too many indexes slow down writes
   - Wrong column order in composite indexes
   - Indexes on low-selectivity columns
   - Forgetting to ANALYZE after index creation
*/

-- ============================================
-- CLEANUP
-- ============================================

-- DROP TABLE IF EXISTS products CASCADE;
