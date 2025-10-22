# Data Storage & Access

## Introduction

Understanding how databases physically store and retrieve data is crucial for performance optimization and system design. The storage layer determines query speed, memory usage, and scalability characteristics. Different storage engines and access patterns suit different workloads.

**Real-World Relevance**: Companies like Facebook use RocksDB (LSM-tree based) for write-heavy workloads, while analytical databases like ClickHouse use column-oriented storage for fast aggregations. Choosing the wrong storage engine can result in 10-100x performance degradation.

---

## 🟢 Basic Level

### Row-Oriented vs Column-Oriented Storage

**Row-Oriented Storage (Row Store)**:

- Stores entire rows together on disk
- Optimized for transactional workloads (OLTP)
- Fast for reading/writing complete records
- Examples: PostgreSQL, MySQL (InnoDB)

**Column-Oriented Storage (Column Store)**:

- Stores columns together on disk
- Optimized for analytical workloads (OLAP)
- Fast for aggregations and scans
- Examples: ClickHouse, Apache Parquet, Vertica

**Visual Representation**:

```
Row-Oriented:
Disk Block 1: [id:1, name:"Alice", age:28, city:"NYC"]
Disk Block 2: [id:2, name:"Bob", age:32, city:"LA"]
Disk Block 3: [id:3, name:"Carol", age:25, city:"NYC"]

Column-Oriented:
Disk Block 1: [id: 1, 2, 3, 4, 5...]
Disk Block 2: [name: "Alice", "Bob", "Carol"...]
Disk Block 3: [age: 28, 32, 25...]
Disk Block 4: [city: "NYC", "LA", "NYC"...]
```

**When to Use Each**:

| Workload Type | Storage Type | Reason |
|---------------|--------------|--------|
| OLTP (Transactions) | Row-Oriented | Need full records, frequent updates |
| OLAP (Analytics) | Column-Oriented | Aggregate queries, read few columns |
| Mixed Workload | Hybrid | Use both or compromise |

### Storage Engines Overview

**InnoDB (MySQL Default)**:

- Row-oriented storage
- ACID compliant with MVCC
- Clustered index (data stored with primary key)
- Good for general-purpose OLTP

**RocksDB**:

- LSM-tree based (Log-Structured Merge-tree)
- Optimized for write-heavy workloads
- Used by Facebook, LinkedIn
- Embeddable key-value store

**WiredTiger (MongoDB Default)**:

- Document-oriented storage
- Compression support
- Concurrent access with MVCC
- Checkpoint-based durability

### How Data is Written

**Basic Write Path**:

1. Application sends write request
2. Database validates and locks resources
3. Write to Write-Ahead Log (WAL) for durability
4. Update in-memory buffer/cache
5. Eventually flush to disk (background process)
6. Return success to application

**Example Write Flow**:

```
INSERT INTO users (name, email) VALUES ('Alice', 'alice@example.com');

1. Parse SQL → 2. Acquire locks → 3. Write to WAL
4. Update buffer pool → 5. Return success
6. (Later) Checkpoint writes to disk
```

### How Data is Read

**Basic Read Path**:

1. Application sends query
2. Check buffer pool (in-memory cache)
3. If cache hit: return data immediately
4. If cache miss: read from disk
5. Load page into buffer pool
6. Return data to application

**Buffer Pool Importance**:

- Keeps frequently accessed data in memory
- Reduces disk I/O (100x faster than disk)
- Typically sized at 70-80% of available RAM

---

## 🟡 Intermediate Level

### Page, Block, and File Organization

**Page**: Smallest unit of data transfer between disk and memory

- Typical size: 4KB, 8KB, or 16KB
- Contains multiple rows (row-store) or column values (column-store)
- Fixed-size for efficient management

**Block**: Physical disk allocation unit

- Operating system level concept
- Usually 4KB or 8KB
- Database pages align with disk blocks

**File Organization**:

```
Database File Structure:
┌─────────────────────────────────────┐
│ File Header (metadata)              │
├─────────────────────────────────────┤
│ Page 0: Table metadata              │
├─────────────────────────────────────┤
│ Page 1: Data (rows 1-50)            │
├─────────────────────────────────────┤
│ Page 2: Data (rows 51-100)          │
├─────────────────────────────────────┤
│ Page 3: Index data                  │
├─────────────────────────────────────┤
│ ...                                 │
└─────────────────────────────────────┘
```

**Page Structure (PostgreSQL)**:

```
┌──────────────────────────────────┐
│ Page Header (24 bytes)           │
│ - LSN, checksum, flags           │
├──────────────────────────────────┤
│ Item Pointers Array              │
│ - Offsets to tuples              │
├──────────────────────────────────┤
│ Free Space                       │
├──────────────────────────────────┤
│ Tuple Data (actual rows)         │
│ - Grows from bottom up           │
├──────────────────────────────────┤
│ Special Space (index-specific)   │
└──────────────────────────────────┘
```

### Data Locality and Access Patterns

**Sequential Access**:

- Reading data in order (e.g., full table scan)
- Very fast on HDDs (100+ MB/s)
- Prefetching helps SSDs too
- Example: `SELECT * FROM users ORDER BY id`

**Random Access**:

- Jumping to different locations
- Slow on HDDs (100-200 IOPS)
- Better on SSDs (10,000+ IOPS)
- Example: `SELECT * FROM users WHERE id IN (5, 1000, 50000)`

**Clustered vs Heap Storage**:

**Clustered** (InnoDB):

```
Primary Key Index = Data
├─ Key: 1 → Row: [1, "Alice", "alice@example.com"]
├─ Key: 2 → Row: [2, "Bob", "bob@example.com"]
└─ Key: 3 → Row: [3, "Carol", "carol@example.com"]

Benefits: Fast primary key lookups, range scans
Drawback: Secondary indexes store primary key (larger)
```

**Heap** (PostgreSQL):

```
Data File (unordered):
Page 1: [Row 1, Row 5, Row 3]
Page 2: [Row 2, Row 4, Row 6]

Index → Points to (page, offset)

Benefits: Fast inserts, smaller secondary indexes
Drawback: Primary key lookup needs index
```

### Write-Ahead Logging (WAL)

**Purpose**: Ensure durability and enable crash recovery

**How WAL Works**:

1. Before modifying data pages, write changes to log
2. Log is sequential (fast writes)
3. Actual data pages updated later (background)
4. On crash: replay log to recover

**WAL Record Structure**:

```
┌─────────────────────────────────────┐
│ LSN (Log Sequence Number)           │
├─────────────────────────────────────┤
│ Transaction ID                      │
├─────────────────────────────────────┤
│ Operation Type (INSERT/UPDATE/DELETE)│
├─────────────────────────────────────┤
│ Table/Page Identifier               │
├─────────────────────────────────────┤
│ Before Image (old data)             │
├─────────────────────────────────────┤
│ After Image (new data)              │
└─────────────────────────────────────┘
```

**Benefits**:

- Durability without immediate disk writes
- Enables point-in-time recovery
- Supports replication (ship WAL to replicas)

**Example**:

```sql
BEGIN;
UPDATE accounts SET balance = balance - 100 WHERE id = 1;
UPDATE accounts SET balance = balance + 100 WHERE id = 2;
COMMIT;

WAL Records:
1. BEGIN transaction 12345
2. UPDATE accounts page 5, offset 10: balance 1000→900
3. UPDATE accounts page 8, offset 20: balance 500→600
4. COMMIT transaction 12345
```

### Buffer Pool Management

**Buffer Pool**: In-memory cache of disk pages

**Replacement Policies**:

**LRU (Least Recently Used)**:

- Evict pages not accessed recently
- Simple and effective
- Used by most databases

**Clock Algorithm**:

- Approximation of LRU
- Uses reference bit
- More efficient than true LRU

**2Q (Two Queue)**:

- Separate queues for first-time and frequent access
- Better for scan-heavy workloads
- Prevents cache pollution

**Buffer Pool Operations**:

```
Read Request:
1. Hash page ID to find buffer pool slot
2. If present (hit): return page
3. If absent (miss):
   a. Find victim page to evict (LRU)
   b. If victim is dirty, write to disk
   c. Load requested page from disk
   d. Update buffer pool
   e. Return page
```

**Dirty Pages**:

- Modified in memory but not yet written to disk
- Tracked by dirty bit
- Flushed during checkpoint or eviction

---

## 🔴 Advanced Level

### LSM Trees vs B-Trees

**B-Tree Storage Engine**:

- In-place updates
- Read-optimized
- Used by: PostgreSQL, MySQL InnoDB

**Characteristics**:

- Random writes (slower)
- Fast point queries
- Good for read-heavy workloads

**LSM-Tree Storage Engine**:

- Append-only writes
- Write-optimized
- Used by: RocksDB, Cassandra, HBase

**Characteristics**:

- Sequential writes (faster)
- Compaction overhead
- Good for write-heavy workloads

**Detailed Comparison**:

| Aspect | B-Tree | LSM-Tree |
|--------|--------|----------|
| **Write Performance** | Moderate (random I/O) | Excellent (sequential I/O) |
| **Read Performance** | Excellent (single lookup) | Good (may need multiple lookups) |
| **Space Amplification** | Low | High (before compaction) |
| **Write Amplification** | High (page rewrites) | Moderate (compaction) |
| **Update Cost** | High (in-place) | Low (append) |
| **Range Scans** | Excellent | Good |

**LSM-Tree Architecture**:

```
Writes → MemTable (in-memory)
           ↓ (when full)
         SSTable Level 0 (disk)
           ↓ (compaction)
         SSTable Level 1
           ↓ (compaction)
         SSTable Level 2
           ↓
         SSTable Level N
```

**Compaction Strategies**:

**Size-Tiered Compaction**:

- Merge SSTables of similar size
- Good for write-heavy workloads
- Higher space amplification

**Leveled Compaction**:

- Merge SSTables into levels
- Lower space amplification
- More predictable performance

### Read and Write Amplification

**Write Amplification**: Ratio of bytes written to storage vs bytes written by application

**B-Tree Write Amplification**:

```
Application writes 100 bytes
→ Database updates page (8KB)
→ WAL write (100 bytes)
→ Data page write (8KB)
→ Index page updates (multiple 8KB pages)

Total: ~32KB written for 100 bytes
Write Amplification: 320x
```

**LSM-Tree Write Amplification**:

```
Application writes 100 bytes
→ MemTable write (100 bytes)
→ Flush to L0 (100 bytes)
→ Compact to L1 (100 bytes × 10)
→ Compact to L2 (100 bytes × 10)

Total: ~2KB written for 100 bytes
Write Amplification: 20x (better than B-tree)
```

**Read Amplification**: Number of disk reads for single query

**B-Tree**: Typically 1-3 reads (traverse tree)
**LSM-Tree**: May need to check multiple levels (bloom filters help)

### Compression Techniques

**Page-Level Compression**:

- Compress entire pages
- Transparent to application
- Trade CPU for I/O

**Dictionary Encoding**:

```
Original: ["USA", "USA", "Canada", "USA", "Mexico"]
Dictionary: {0: "USA", 1: "Canada", 2: "Mexico"}
Encoded: [0, 0, 1, 0, 2]

Savings: ~60% for repeated values
```

**Run-Length Encoding (RLE)**:

```
Original: [1, 1, 1, 1, 2, 2, 3, 3, 3]
Encoded: [(1, 4), (2, 2), (3, 3)]

Best for: Sorted data with repeats
```

**Delta Encoding**:

```
Original: [1000, 1001, 1002, 1003]
Encoded: [1000, +1, +1, +1]

Best for: Sequential or time-series data
```

**Bit Packing**:

```
Store small integers in fewer bits
Values 0-255: Use 8 bits instead of 32/64
Savings: 75% for small integers
```

### Advanced Access Patterns

**Index-Only Scans**:

- Query satisfied entirely from index
- No need to access table data
- Requires covering index

```sql
CREATE INDEX idx_users_email_name ON users(email, name);

-- Index-only scan (fast)
SELECT email, name FROM users WHERE email LIKE 'a%';

-- Requires table access (slower)
SELECT email, name, age FROM users WHERE email LIKE 'a%';
```

**Bitmap Index Scans**:

- Combine multiple indexes
- Use bitmap to track matching rows
- Efficient for multiple conditions

```sql
-- Uses bitmap scan
SELECT * FROM users 
WHERE age > 25 AND city = 'NYC' AND status = 'active';

Process:
1. Scan age index → bitmap of matching rows
2. Scan city index → bitmap of matching rows
3. Scan status index → bitmap of matching rows
4. AND bitmaps together
5. Fetch only matching rows
```

**Parallel Sequential Scans**:

- Split table into chunks
- Multiple workers scan in parallel
- Aggregate results

```sql
-- PostgreSQL parallel scan
SET max_parallel_workers_per_gather = 4;

SELECT COUNT(*) FROM large_table WHERE condition;
-- Uses 4 workers to scan table in parallel
```

---

## Best Practices

### 1. Choose Right Storage Engine

- OLTP: Row-oriented (InnoDB, PostgreSQL)
- OLAP: Column-oriented (ClickHouse, Parquet)
- Write-heavy: LSM-tree (RocksDB, Cassandra)
- Read-heavy: B-tree (PostgreSQL, MySQL)

### 2. Optimize Buffer Pool

- Size: 70-80% of available RAM
- Monitor hit ratio (target >99%)
- Tune replacement policy for workload

### 3. Leverage Data Locality

- Use clustered indexes for range queries
- Partition large tables by access pattern
- Keep related data together

### 4. Minimize Write Amplification

- Batch writes when possible
- Use appropriate page size
- Consider LSM-trees for write-heavy workloads

### 5. Enable Compression

- Significant space savings (50-90%)
- Reduces I/O (more data per page)
- Monitor CPU overhead

---

## Common Anti-Patterns

❌ **Wrong Storage Engine**: Using row-store for analytics
❌ **Small Buffer Pool**: Not allocating enough memory
❌ **Ignoring WAL**: Disabling WAL for "performance"
❌ **Random Access on HDD**: Not using SSDs for random workloads
❌ **No Compression**: Wasting storage and I/O bandwidth

---

## Summary

- **Row-oriented storage** is optimal for OLTP workloads requiring full record access
- **Column-oriented storage** excels at analytical queries scanning few columns
- **Pages** are the fundamental unit of storage and transfer
- **WAL** ensures durability and enables recovery
- **Buffer pool** caches hot data in memory for fast access
- **LSM-trees** optimize writes at the cost of read complexity
- **Compression** reduces storage and I/O at the cost of CPU
- **Data locality** significantly impacts query performance

---

## Further Reading

- "Database Internals" by Alex Petrov
- PostgreSQL Internals: <https://www.postgresql.org/docs/current/storage.html>
- RocksDB Wiki: <https://github.com/facebook/rocksdb/wiki>
- "Designing Data-Intensive Applications" - Chapter 3

---

**Previous**: [← Database Concepts](../01-database-concepts-models/lesson.md) | **Next**: [Indexing →](../03-indexing-query-optimization/lesson.md)
