# Indexing & Query Optimization

## Introduction

Indexes are the single most important factor in database query performance. A well-designed index can reduce query time from minutes to milliseconds, while a missing or poorly chosen index can bring a database to its knees. Understanding indexing strategies and query optimization is essential for building performant applications.

**Real-World Relevance**: At scale, the difference between an indexed and non-indexed query can mean the difference between serving 10 requests per second vs 10,000 requests per second. Companies like Amazon report that every 100ms of latency costs them 1% in sales.

---

## 🟢 Basic Level

### What is an Index?

An index is a data structure that improves the speed of data retrieval operations. Think of it like a book's index - instead of reading every page to find a topic, you look it up in the index and jump directly to the relevant pages.

**Without Index**:
```
Query: Find user with email 'alice@example.com'
Process: Scan all 1,000,000 rows
Time: 500ms
```

**With Index**:
```
Query: Find user with email 'alice@example.com'
Process: B-tree lookup → Direct row access
Time: 2ms
```

### Primary vs Secondary Indexes

**Primary Index**:
- Built on primary key
- Automatically created
- Unique by definition
- In clustered storage (InnoDB), data is stored with primary key

**Secondary Index**:
- Created on non-primary key columns
- Can be unique or non-unique
- Points to primary key (clustered) or row location (heap)

**Example**:
```sql
CREATE TABLE users (
    id SERIAL PRIMARY KEY,        -- Primary index created automatically
    email VARCHAR(255) UNIQUE,    -- Unique secondary index
    name VARCHAR(255),
    created_at TIMESTAMP
);

-- Create secondary indexes
CREATE INDEX idx_users_name ON users(name);
CREATE INDEX idx_users_created ON users(created_at);
```

### B-Tree Indexes (Most Common)

**Structure**: Balanced tree with sorted keys
- Root node at top
- Internal nodes for navigation
- Leaf nodes contain actual data/pointers

**Characteristics**:
- ✅ Fast lookups: O(log n)
- ✅ Range queries: Efficient
- ✅ Sorting: Pre-sorted data
- ❌ Write overhead: Tree rebalancing

**When to Use**:
- Equality searches: `WHERE id = 100`
- Range queries: `WHERE age BETWEEN 25 AND 35`
- Sorting: `ORDER BY created_at`
- Prefix matching: `WHERE name LIKE 'Alice%'`

**Example**:
```sql
-- B-tree index (default)
CREATE INDEX idx_users_age ON users(age);

-- Queries that benefit
SELECT * FROM users WHERE age = 30;              -- Exact match
SELECT * FROM users WHERE age > 25;              -- Range
SELECT * FROM users WHERE age BETWEEN 25 AND 35; -- Range
SELECT * FROM users ORDER BY age LIMIT 10;       -- Sorted access
```

### Hash Indexes

**Structure**: Hash table mapping keys to row locations
- Hash function converts key to bucket number
- Direct lookup in bucket

**Characteristics**:
- ✅ Very fast equality: O(1)
- ❌ No range queries
- ❌ No sorting
- ❌ No prefix matching

**When to Use**:
- Only equality comparisons
- High cardinality columns
- Memory-based storage (Redis)

**Example**:
```sql
-- Hash index (PostgreSQL)
CREATE INDEX idx_users_email_hash ON users USING HASH (email);

-- Good query
SELECT * FROM users WHERE email = 'alice@example.com';  -- Fast

-- Bad queries (won't use hash index)
SELECT * FROM users WHERE email LIKE 'alice%';          -- No prefix
SELECT * FROM users ORDER BY email;                      -- No sorting
```

### How Indexes Speed Up Queries

**Without Index (Full Table Scan)**:
```
1. Read page 1 → Check all rows
2. Read page 2 → Check all rows
3. Read page 3 → Check all rows
...
N. Read page N → Check all rows

I/O Operations: N pages
Time: O(n)
```

**With Index (Index Scan)**:
```
1. Read index root → Navigate to branch
2. Read index branch → Navigate to leaf
3. Read index leaf → Get row pointer
4. Read data page → Return row

I/O Operations: 3-4 pages
Time: O(log n)
```

---

## 🟡 Intermediate Level

### Covering Indexes

**Definition**: Index contains all columns needed by a query, eliminating the need to access the table.

**Benefits**:
- No table lookup required
- Fewer I/O operations
- Faster query execution

**Example**:
```sql
-- Non-covering index
CREATE INDEX idx_users_email ON users(email);

-- Query needs name too (requires table lookup)
SELECT email, name FROM users WHERE email = 'alice@example.com';

-- Covering index
CREATE INDEX idx_users_email_name ON users(email, name);

-- Now query is satisfied entirely from index (faster!)
SELECT email, name FROM users WHERE email = 'alice@example.com';
```

**PostgreSQL INCLUDE Syntax**:
```sql
-- Include non-key columns in index
CREATE INDEX idx_users_email_covering ON users(email) INCLUDE (name, created_at);

-- Query uses covering index
SELECT email, name, created_at 
FROM users 
WHERE email = 'alice@example.com';
```

### Compound (Composite) Indexes

**Definition**: Index on multiple columns

**Column Order Matters**:
```sql
CREATE INDEX idx_users_city_age ON users(city, age);

-- ✅ Uses index (leftmost prefix)
SELECT * FROM users WHERE city = 'NYC';
SELECT * FROM users WHERE city = 'NYC' AND age = 30;

-- ❌ Doesn't use index (skips leftmost column)
SELECT * FROM users WHERE age = 30;
```

**Leftmost Prefix Rule**:
- Index on (A, B, C) can be used for:
  - WHERE A = ?
  - WHERE A = ? AND B = ?
  - WHERE A = ? AND B = ? AND C = ?
- But NOT for:
  - WHERE B = ?
  - WHERE C = ?
  - WHERE B = ? AND C = ?

**Choosing Column Order**:
1. **Equality first**: Columns in WHERE with `=`
2. **Range second**: Columns with `>`, `<`, `BETWEEN`
3. **High cardinality first**: More unique values
4. **Most selective first**: Filters most rows

**Example**:
```sql
-- Good order: equality (city) before range (age)
CREATE INDEX idx_users_city_age ON users(city, age);

SELECT * FROM users 
WHERE city = 'NYC' AND age > 25;  -- Efficient

-- Bad order: range (age) before equality (city)
CREATE INDEX idx_users_age_city ON users(age, city);

SELECT * FROM users 
WHERE city = 'NYC' AND age > 25;  -- Less efficient
```

### Partial Indexes

**Definition**: Index on subset of rows matching a condition

**Benefits**:
- Smaller index size
- Faster index maintenance
- Optimized for specific queries

**Example**:
```sql
-- Index only active users
CREATE INDEX idx_active_users ON users(email) WHERE status = 'active';

-- Query must match condition
SELECT * FROM users WHERE email = 'alice@example.com' AND status = 'active';
-- Uses partial index

SELECT * FROM users WHERE email = 'alice@example.com';
-- Doesn't use partial index (missing status condition)
```

**Use Cases**:
- Soft deletes: `WHERE deleted_at IS NULL`
- Status filtering: `WHERE status = 'active'`
- Date ranges: `WHERE created_at > '2024-01-01'`

### Unique Indexes

**Definition**: Enforces uniqueness constraint while providing index benefits

**Example**:
```sql
-- Unique index
CREATE UNIQUE INDEX idx_users_email_unique ON users(email);

-- Prevents duplicates
INSERT INTO users (email, name) VALUES ('alice@example.com', 'Alice');  -- OK
INSERT INTO users (email, name) VALUES ('alice@example.com', 'Alice2'); -- ERROR

-- Composite unique index
CREATE UNIQUE INDEX idx_users_email_tenant ON users(email, tenant_id);
-- Allows same email across different tenants
```

### Query Execution Plans

**EXPLAIN**: Shows how database will execute a query

**Basic Usage**:
```sql
EXPLAIN SELECT * FROM users WHERE email = 'alice@example.com';
```

**EXPLAIN ANALYZE**: Actually runs query and shows real statistics
```sql
EXPLAIN ANALYZE SELECT * FROM users WHERE email = 'alice@example.com';
```

**Key Metrics**:
- **Seq Scan**: Full table scan (slow)
- **Index Scan**: Using index (fast)
- **Index Only Scan**: Covering index (fastest)
- **Bitmap Index Scan**: Multiple indexes combined
- **Cost**: Estimated execution cost
- **Rows**: Estimated rows returned
- **Actual Time**: Real execution time (with ANALYZE)

**Example Output**:
```
Index Scan using idx_users_email on users  (cost=0.42..8.44 rows=1 width=100)
  Index Cond: (email = 'alice@example.com')
  Planning Time: 0.123 ms
  Execution Time: 0.045 ms
```

---

## 🔴 Advanced Level

### Specialized Indexes

#### GiST (Generalized Search Tree)
**Use Cases**: Geometric data, full-text search, range types

```sql
-- Geometric index
CREATE INDEX idx_locations_point ON locations USING GIST (coordinates);

-- Find nearby locations
SELECT * FROM locations 
WHERE coordinates <-> point(40.7128, -74.0060) < 10;
```

#### GIN (Generalized Inverted Index)
**Use Cases**: Arrays, JSONB, full-text search

```sql
-- JSONB index
CREATE INDEX idx_users_metadata ON users USING GIN (metadata);

-- Query JSONB
SELECT * FROM users WHERE metadata @> '{"premium": true}';

-- Array index
CREATE INDEX idx_posts_tags ON posts USING GIN (tags);

-- Query array
SELECT * FROM posts WHERE tags @> ARRAY['postgresql', 'database'];
```

#### Full-Text Search Indexes
```sql
-- Create tsvector column
ALTER TABLE articles ADD COLUMN search_vector tsvector;

-- Update search vector
UPDATE articles 
SET search_vector = to_tsvector('english', title || ' ' || content);

-- Create GIN index
CREATE INDEX idx_articles_search ON articles USING GIN (search_vector);

-- Full-text search
SELECT * FROM articles 
WHERE search_vector @@ to_tsquery('english', 'postgresql & performance');
```

### Index Maintenance

**Monitoring Index Usage**:
```sql
-- Find unused indexes
SELECT 
    schemaname,
    tablename,
    indexname,
    idx_scan,
    pg_size_pretty(pg_relation_size(indexrelid)) AS index_size
FROM pg_stat_user_indexes
WHERE idx_scan = 0
  AND indexrelname NOT LIKE '%_pkey'
ORDER BY pg_relation_size(indexrelid) DESC;
```

**Index Bloat**:
```sql
-- Rebuild bloated index
REINDEX INDEX idx_users_email;

-- Rebuild all indexes on table
REINDEX TABLE users;
```

**Concurrent Index Creation**:
```sql
-- Create index without locking table
CREATE INDEX CONCURRENTLY idx_users_name ON users(name);
```

### Query Optimization Techniques

**1. Avoid SELECT ***:
```sql
-- Bad
SELECT * FROM users WHERE id = 1;

-- Good
SELECT id, name, email FROM users WHERE id = 1;
```

**2. Use EXISTS instead of COUNT**:
```sql
-- Bad (counts all)
SELECT COUNT(*) > 0 FROM orders WHERE user_id = 1;

-- Good (stops at first match)
SELECT EXISTS(SELECT 1 FROM orders WHERE user_id = 1);
```

**3. Avoid Functions on Indexed Columns**:
```sql
-- Bad (can't use index)
SELECT * FROM users WHERE LOWER(email) = 'alice@example.com';

-- Good (uses index)
SELECT * FROM users WHERE email = 'alice@example.com';

-- Or create functional index
CREATE INDEX idx_users_email_lower ON users(LOWER(email));
```

**4. Use LIMIT for Large Result Sets**:
```sql
-- Bad (returns all rows)
SELECT * FROM users ORDER BY created_at DESC;

-- Good (returns only needed rows)
SELECT * FROM users ORDER BY created_at DESC LIMIT 100;
```

**5. Batch Operations**:
```sql
-- Bad (N queries)
INSERT INTO users (name) VALUES ('User1');
INSERT INTO users (name) VALUES ('User2');
...

-- Good (1 query)
INSERT INTO users (name) VALUES ('User1'), ('User2'), ('User3'), ...;
```

---

## Common Performance Pitfalls

❌ **Missing Indexes**: Not indexing foreign keys and WHERE columns
❌ **Too Many Indexes**: Slows down writes, wastes space
❌ **Wrong Index Type**: Using B-tree for equality-only queries
❌ **Ignoring Column Order**: Composite index with wrong order
❌ **Functions on Columns**: `WHERE YEAR(date) = 2024` can't use index
❌ **Implicit Type Conversion**: `WHERE id = '123'` (string vs int)
❌ **OR Conditions**: Often can't use indexes efficiently
❌ **NOT IN / NOT EXISTS**: Usually slower than alternatives

---

## Best Practices

### 1. Index Strategy
- Index foreign keys
- Index columns in WHERE, JOIN, ORDER BY
- Use covering indexes for hot queries
- Monitor and remove unused indexes

### 2. Query Patterns
- Use EXPLAIN ANALYZE regularly
- Optimize slow queries first (80/20 rule)
- Cache frequently accessed data
- Use connection pooling

### 3. Maintenance
- Run VACUUM regularly
- Rebuild bloated indexes
- Update statistics with ANALYZE
- Monitor index usage

### 4. Testing
- Test with production-like data volume
- Benchmark before and after index changes
- Monitor query performance in production

---

## Summary

- **Indexes** dramatically improve query performance but add write overhead
- **B-tree indexes** are the default and work for most use cases
- **Covering indexes** eliminate table lookups for maximum performance
- **Composite indexes** require careful column ordering
- **Specialized indexes** (GiST, GIN) optimize specific data types
- **EXPLAIN ANALYZE** is essential for understanding query performance
- **Index maintenance** prevents bloat and ensures optimal performance

---

## Further Reading

- "Use The Index, Luke!" by Markus Winand
- PostgreSQL Index Documentation: https://www.postgresql.org/docs/current/indexes.html
- MySQL Index Optimization: https://dev.mysql.com/doc/refman/8.0/en/optimization-indexes.html

---

**Previous**: [← Data Storage](../02-data-storage-access/lesson.md) | **Next**: [Transactions →](../04-transactions-consistency/lesson.md)
