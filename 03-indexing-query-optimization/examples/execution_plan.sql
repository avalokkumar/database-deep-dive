-- ============================================
-- Query Execution Plan Analysis
-- Understanding EXPLAIN and EXPLAIN ANALYZE
-- ============================================

-- Create sample tables
DROP TABLE IF EXISTS employees CASCADE;
DROP TABLE IF EXISTS departments CASCADE;
DROP TABLE IF EXISTS salaries CASCADE;

CREATE TABLE departments (
    dept_id SERIAL PRIMARY KEY,
    dept_name VARCHAR(100) NOT NULL,
    location VARCHAR(100)
);

CREATE TABLE employees (
    emp_id SERIAL PRIMARY KEY,
    dept_id INTEGER REFERENCES departments(dept_id),
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) UNIQUE,
    hire_date DATE NOT NULL,
    job_title VARCHAR(100),
    manager_id INTEGER REFERENCES employees(emp_id)
);

CREATE TABLE salaries (
    salary_id SERIAL PRIMARY KEY,
    emp_id INTEGER REFERENCES employees(emp_id),
    amount DECIMAL(10, 2) NOT NULL,
    effective_date DATE NOT NULL,
    end_date DATE
);

-- Insert sample data
INSERT INTO departments (dept_name, location) VALUES
    ('Engineering', 'San Francisco'),
    ('Sales', 'New York'),
    ('Marketing', 'Los Angeles'),
    ('HR', 'Chicago'),
    ('Finance', 'Boston');

INSERT INTO employees (dept_id, name, email, hire_date, job_title, manager_id)
SELECT 
    (i % 5) + 1,
    'Employee ' || i,
    'emp' || i || '@company.com',
    DATE '2020-01-01' + (random() * 1000)::INTEGER,
    CASE (i % 4)
        WHEN 0 THEN 'Engineer'
        WHEN 1 THEN 'Manager'
        WHEN 2 THEN 'Analyst'
        ELSE 'Specialist'
    END,
    CASE WHEN i > 100 THEN (i % 100) + 1 ELSE NULL END
FROM generate_series(1, 10000) AS i;

INSERT INTO salaries (emp_id, amount, effective_date, end_date)
SELECT 
    i,
    50000 + (random() * 100000)::DECIMAL(10, 2),
    DATE '2020-01-01' + (random() * 1000)::INTEGER,
    CASE WHEN random() > 0.3 THEN NULL ELSE DATE '2023-12-31' END
FROM generate_series(1, 10000) AS i;

ANALYZE departments;
ANALYZE employees;
ANALYZE salaries;

-- ============================================
-- SCENARIO 1: Basic EXPLAIN
-- ============================================

-- Simple EXPLAIN (no execution)
EXPLAIN
SELECT * FROM employees WHERE dept_id = 1;

/*
Output:
Seq Scan on employees  (cost=0.00..180.00 rows=2000 width=...)
  Filter: (dept_id = 1)

Components:
- Seq Scan: Sequential scan (full table scan)
- cost=0.00..180.00: Startup cost..Total cost
- rows=2000: Estimated rows returned
- width=...: Average row width in bytes
*/

-- ============================================
-- SCENARIO 2: EXPLAIN ANALYZE (with execution)
-- ============================================

EXPLAIN ANALYZE
SELECT * FROM employees WHERE dept_id = 1;

/*
Output:
Seq Scan on employees  (cost=0.00..180.00 rows=2000 width=...) 
                       (actual time=0.123..5.678 rows=2000 loops=1)
  Filter: (dept_id = 1)
  Rows Removed by Filter: 8000
Planning Time: 0.234 ms
Execution Time: 6.123 ms

New information:
- actual time: Real execution time (startup..total)
- actual rows: Actual rows returned
- loops: Number of times node executed
- Rows Removed: Rows filtered out
- Planning/Execution Time: Query planning and execution time
*/

-- ============================================
-- SCENARIO 3: EXPLAIN with BUFFERS
-- ============================================

EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM employees WHERE dept_id = 1;

/*
Output includes:
Buffers: shared hit=80 read=20

Buffer statistics:
- shared hit: Pages found in buffer cache
- shared read: Pages read from disk
- temp read/written: Temporary file I/O
- local hit/read: Local buffer usage
*/

-- ============================================
-- SCENARIO 4: Sequential Scan
-- ============================================

-- Force sequential scan
SET enable_indexscan = off;
SET enable_bitmapscan = off;

EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM employees WHERE emp_id < 100;

/*
Seq Scan on employees
  Filter: (emp_id < 100)
  Rows Removed by Filter: 9901
  Buffers: shared hit=80

Characteristics:
- Reads entire table
- Good for: Large result sets (>5-10% of table)
- Bad for: Small result sets, selective queries
*/

-- Reset settings
RESET enable_indexscan;
RESET enable_bitmapscan;

-- ============================================
-- SCENARIO 5: Index Scan
-- ============================================

-- Create index
CREATE INDEX idx_employees_dept ON employees(dept_id);
ANALYZE employees;

EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM employees WHERE dept_id = 1;

/*
Index Scan using idx_employees_dept on employees
  Index Cond: (dept_id = 1)
  Buffers: shared hit=15

Characteristics:
- Uses B-tree index
- Random access to table pages
- Good for: Small result sets, selective queries
- Cost: Index pages + Table pages
*/

-- ============================================
-- SCENARIO 6: Index Only Scan
-- ============================================

-- Create covering index
CREATE INDEX idx_employees_dept_name ON employees(dept_id) INCLUDE (name);

EXPLAIN (ANALYZE, BUFFERS)
SELECT dept_id, name FROM employees WHERE dept_id = 1;

/*
Index Only Scan using idx_employees_dept_name on employees
  Index Cond: (dept_id = 1)
  Heap Fetches: 0
  Buffers: shared hit=8

Characteristics:
- All data from index
- No table access needed
- Fastest option
- Requires VACUUM for visibility map
*/

-- ============================================
-- SCENARIO 7: Bitmap Index Scan
-- ============================================

-- Create multiple indexes
CREATE INDEX idx_employees_hire_date ON employees(hire_date);
CREATE INDEX idx_employees_job_title ON employees(job_title);
ANALYZE employees;

EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM employees 
WHERE dept_id = 1 
  AND hire_date > '2022-01-01'
  AND job_title = 'Engineer';

/*
Bitmap Heap Scan on employees
  Recheck Cond: (dept_id = 1 AND hire_date > '2022-01-01' AND job_title = 'Engineer')
  Buffers: shared hit=25
  -> BitmapAnd
       -> Bitmap Index Scan on idx_employees_dept
            Index Cond: (dept_id = 1)
       -> Bitmap Index Scan on idx_employees_hire_date
            Index Cond: (hire_date > '2022-01-01')
       -> Bitmap Index Scan on idx_employees_job_title
            Index Cond: (job_title = 'Engineer')

Characteristics:
- Combines multiple indexes
- Creates bitmap of matching rows
- Single pass through table
- Good for: Multiple conditions, moderate selectivity
*/

-- ============================================
-- SCENARIO 8: Nested Loop Join
-- ============================================

EXPLAIN (ANALYZE, BUFFERS)
SELECT e.name, d.dept_name
FROM employees e
JOIN departments d ON e.dept_id = d.dept_id
WHERE d.dept_name = 'Engineering';

/*
Nested Loop
  Buffers: shared hit=50
  -> Seq Scan on departments d
       Filter: (dept_name = 'Engineering')
       Rows Removed by Filter: 4
  -> Index Scan using idx_employees_dept on employees e
       Index Cond: (dept_id = d.dept_id)

Characteristics:
- For each row in outer table, scan inner table
- Good for: Small outer table, indexed inner table
- Cost: O(n * m) but with index O(n * log m)
*/

-- ============================================
-- SCENARIO 9: Hash Join
-- ============================================

-- Force hash join
SET enable_nestloop = off;

EXPLAIN (ANALYZE, BUFFERS)
SELECT e.name, d.dept_name
FROM employees e
JOIN departments d ON e.dept_id = d.dept_id;

/*
Hash Join
  Hash Cond: (e.dept_id = d.dept_id)
  Buffers: shared hit=100
  -> Seq Scan on employees e
  -> Hash
       Buckets: 1024  Batches: 1  Memory Usage: 10kB
       -> Seq Scan on departments d

Characteristics:
- Build hash table from smaller table
- Probe with larger table
- Good for: Large tables, equi-joins
- Requires: Memory for hash table
*/

RESET enable_nestloop;

-- ============================================
-- SCENARIO 10: Merge Join
-- ============================================

-- Create sorted indexes
CREATE INDEX idx_employees_dept_sorted ON employees(dept_id);
CREATE INDEX idx_departments_id_sorted ON departments(dept_id);
ANALYZE employees;
ANALYZE departments;

-- Force merge join
SET enable_hashjoin = off;
SET enable_nestloop = off;

EXPLAIN (ANALYZE, BUFFERS)
SELECT e.name, d.dept_name
FROM employees e
JOIN departments d ON e.dept_id = d.dept_id
ORDER BY e.dept_id;

/*
Merge Join
  Merge Cond: (e.dept_id = d.dept_id)
  -> Index Scan using idx_employees_dept_sorted on employees e
  -> Sort
       Sort Key: d.dept_id
       -> Seq Scan on departments d

Characteristics:
- Both inputs must be sorted
- Single pass through both tables
- Good for: Pre-sorted data, large tables
- No memory overhead (unlike hash join)
*/

RESET enable_hashjoin;
RESET enable_nestloop;

-- ============================================
-- SCENARIO 11: Subquery Execution
-- ============================================

-- Subquery with IN
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM employees
WHERE dept_id IN (SELECT dept_id FROM departments WHERE location = 'San Francisco');

/*
Hash Semi Join
  Hash Cond: (employees.dept_id = departments.dept_id)
  -> Seq Scan on employees
  -> Hash
       -> Seq Scan on departments
            Filter: (location = 'San Francisco')

Semi Join: Returns rows from left table that have match in right table
*/

-- Subquery with EXISTS
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM employees e
WHERE EXISTS (
    SELECT 1 FROM salaries s 
    WHERE s.emp_id = e.emp_id AND s.amount > 100000
);

/*
Hash Semi Join
  Hash Cond: (e.emp_id = s.emp_id)
  -> Seq Scan on employees e
  -> Hash
       -> Seq Scan on salaries s
            Filter: (amount > 100000)
*/

-- ============================================
-- SCENARIO 12: Aggregate Operations
-- ============================================

EXPLAIN (ANALYZE, BUFFERS)
SELECT dept_id, COUNT(*), AVG(amount)
FROM employees e
JOIN salaries s ON e.emp_id = s.emp_id
GROUP BY dept_id;

/*
HashAggregate
  Group Key: e.dept_id
  Batches: 1  Memory Usage: 24kB
  -> Hash Join
       Hash Cond: (s.emp_id = e.emp_id)
       -> Seq Scan on salaries s
       -> Hash
            -> Seq Scan on employees e

Aggregate methods:
- HashAggregate: Uses hash table (fast, needs memory)
- GroupAggregate: Requires sorted input (slower, less memory)
*/

-- ============================================
-- SCENARIO 13: Sorting Operations
-- ============================================

EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM employees
ORDER BY hire_date DESC
LIMIT 100;

/*
Limit
  -> Sort
       Sort Key: hire_date DESC
       Sort Method: top-N heapsort  Memory: 50kB
       -> Seq Scan on employees

Sort methods:
- quicksort: In-memory sort
- top-N heapsort: For LIMIT queries
- external merge: Disk-based sort (work_mem exceeded)
*/

-- With index
CREATE INDEX idx_employees_hire_date_desc ON employees(hire_date DESC);
ANALYZE employees;

EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM employees
ORDER BY hire_date DESC
LIMIT 100;

/*
Limit
  -> Index Scan using idx_employees_hire_date_desc on employees

No sort needed! Index provides sorted data.
*/

-- ============================================
-- SCENARIO 14: CTE (Common Table Expression)
-- ============================================

EXPLAIN (ANALYZE, BUFFERS)
WITH high_earners AS (
    SELECT emp_id, amount
    FROM salaries
    WHERE amount > 100000
)
SELECT e.name, h.amount
FROM employees e
JOIN high_earners h ON e.emp_id = h.emp_id;

/*
Hash Join
  -> Seq Scan on employees e
  -> Hash
       -> CTE Scan on high_earners h
            CTE high_earners
              -> Seq Scan on salaries
                   Filter: (amount > 100000)

CTEs are optimization fences (materialized by default)
Use inline subquery or MATERIALIZED/NOT MATERIALIZED hint
*/

-- ============================================
-- SCENARIO 15: Window Functions
-- ============================================

EXPLAIN (ANALYZE, BUFFERS)
SELECT 
    name,
    amount,
    ROW_NUMBER() OVER (PARTITION BY dept_id ORDER BY amount DESC) AS rank
FROM employees e
JOIN salaries s ON e.emp_id = s.emp_id;

/*
WindowAgg
  -> Sort
       Sort Key: e.dept_id, s.amount DESC
       -> Hash Join
            -> Seq Scan on employees e
            -> Hash
                 -> Seq Scan on salaries s

Window functions require sorted input
*/

-- ============================================
-- SCENARIO 16: Parallel Query Execution
-- ============================================

-- Enable parallel execution
SET max_parallel_workers_per_gather = 4;

EXPLAIN (ANALYZE, BUFFERS)
SELECT COUNT(*) FROM employees;

/*
Finalize Aggregate
  -> Gather
       Workers Planned: 4
       Workers Launched: 4
       -> Partial Aggregate
            -> Parallel Seq Scan on employees

Parallel execution:
- Divides work among workers
- Good for: Large tables, CPU-bound operations
- Overhead: Worker coordination
*/

-- ============================================
-- SCENARIO 17: Cost Estimation Analysis
-- ============================================

-- Compare costs
EXPLAIN
SELECT * FROM employees WHERE dept_id = 1;  -- Index scan

EXPLAIN
SELECT * FROM employees WHERE dept_id < 3;  -- Might use seq scan

/*
Cost components:
- Startup cost: Cost before first row
- Total cost: Cost to return all rows
- Row estimate: Estimated rows
- Width: Average row size

Cost calculation:
- seq_page_cost = 1.0 (default)
- random_page_cost = 4.0 (default)
- cpu_tuple_cost = 0.01 (default)
- cpu_operator_cost = 0.0025 (default)

Total cost = (pages * page_cost) + (rows * cpu_cost)
*/

-- ============================================
-- SCENARIO 18: Analyzing Slow Queries
-- ============================================

-- Identify slow query
EXPLAIN (ANALYZE, BUFFERS, VERBOSE)
SELECT 
    e.name,
    d.dept_name,
    s.amount,
    COUNT(*) OVER (PARTITION BY e.dept_id) AS dept_count
FROM employees e
JOIN departments d ON e.dept_id = d.dept_id
JOIN salaries s ON e.emp_id = s.emp_id
WHERE s.amount > 80000
ORDER BY s.amount DESC;

/*
Analysis checklist:
1. ✓ Check for Seq Scan on large tables
2. ✓ Look for high "Rows Removed by Filter"
3. ✓ Check actual rows vs estimated rows (cardinality mismatch)
4. ✓ Look for expensive sorts
5. ✓ Check buffer hit ratio
6. ✓ Identify missing indexes
7. ✓ Look for nested loops on large tables
*/

-- ============================================
-- SCENARIO 19: Statistics and Cardinality
-- ============================================

-- Check statistics
SELECT 
    attname,
    n_distinct,
    most_common_vals,
    most_common_freqs
FROM pg_stats
WHERE tablename = 'employees'
  AND attname IN ('dept_id', 'job_title');

-- Update statistics
ANALYZE employees;

-- Increase statistics target for better estimates
ALTER TABLE employees ALTER COLUMN dept_id SET STATISTICS 1000;
ANALYZE employees;

-- ============================================
-- KEY TAKEAWAYS
-- ============================================

/*
EXPLAIN Output Components:
1. Node Type: Scan, Join, Aggregate, Sort
2. Cost: Startup..Total (relative units)
3. Rows: Estimated rows
4. Width: Average row size
5. Actual Time: Real execution time (with ANALYZE)
6. Buffers: I/O statistics (with BUFFERS)

Common Node Types:
- Seq Scan: Full table scan
- Index Scan: B-tree index lookup
- Index Only Scan: Covering index
- Bitmap Scan: Multiple index combination
- Nested Loop: Join method for small tables
- Hash Join: Join method for large tables
- Merge Join: Join method for sorted data

Optimization Strategies:
1. Add missing indexes
2. Use covering indexes
3. Update statistics (ANALYZE)
4. Rewrite queries
5. Adjust work_mem for sorts
6. Consider partitioning
7. Use appropriate join methods
*/

-- ============================================
-- CLEANUP
-- ============================================

-- DROP TABLE IF EXISTS salaries CASCADE;
-- DROP TABLE IF EXISTS employees CASCADE;
-- DROP TABLE IF EXISTS departments CASCADE;
