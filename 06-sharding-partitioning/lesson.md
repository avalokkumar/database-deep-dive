# Sharding & Partitioning

## Introduction

Sharding and partitioning are techniques for distributing data across multiple databases or tables to improve performance and scalability. While partitioning divides data within a single database, sharding distributes data across multiple database servers.

**Real-World Relevance**: Instagram shards user data across thousands of PostgreSQL instances. Discord shards messages by channel. Without sharding, these systems couldn't handle billions of users and trillions of messages.

---

## 🟢 Basic Level

### Partitioning vs Sharding

**Partitioning**: Dividing a large table into smaller pieces within the same database

- Horizontal: Split rows across partitions
- Vertical: Split columns across tables

**Sharding**: Distributing data across multiple database servers

- Each shard is an independent database
- Application routes queries to correct shard

### Horizontal Partitioning

**Definition**: Split table rows based on partition key.

**Example**:

```sql
-- Orders table partitioned by date
CREATE TABLE orders_2023_q1 (CHECK (order_date >= '2023-01-01' AND order_date < '2023-04-01'));
CREATE TABLE orders_2023_q2 (CHECK (order_date >= '2023-04-01' AND order_date < '2023-07-01'));
CREATE TABLE orders_2023_q3 (CHECK (order_date >= '2023-07-01' AND order_date < '2023-10-01'));
CREATE TABLE orders_2023_q4 (CHECK (order_date >= '2023-10-01' AND order_date < '2024-01-01'));
```

**Benefits**:

- Improved query performance (scan fewer rows)
- Easier data management (drop old partitions)
- Better maintenance (vacuum/analyze smaller tables)

### Vertical Partitioning

**Definition**: Split table columns into separate tables.

**Example**:

```sql
-- User core data (frequently accessed)
CREATE TABLE users_core (
    user_id INTEGER PRIMARY KEY,
    username VARCHAR(255),
    email VARCHAR(255),
    created_at TIMESTAMP
);

-- User profile data (infrequently accessed)
CREATE TABLE users_profile (
    user_id INTEGER PRIMARY KEY REFERENCES users_core(user_id),
    bio TEXT,
    avatar_url TEXT,
    preferences JSONB
);
```

**Benefits**:

- Reduce I/O for queries needing few columns
- Separate hot and cold data
- Different storage/indexing strategies

---

## 🟡 Intermediate Level

### PostgreSQL Native Partitioning

**Range Partitioning**:

```sql
CREATE TABLE orders (
    order_id BIGSERIAL,
    customer_id INTEGER,
    order_date DATE NOT NULL,
    total_amount DECIMAL(10, 2)
) PARTITION BY RANGE (order_date);

CREATE TABLE orders_2023 PARTITION OF orders
    FOR VALUES FROM ('2023-01-01') TO ('2024-01-01');

CREATE TABLE orders_2024 PARTITION OF orders
    FOR VALUES FROM ('2024-01-01') TO ('2025-01-01');
```

**List Partitioning**:

```sql
CREATE TABLE users (
    user_id BIGSERIAL,
    username VARCHAR(255),
    country VARCHAR(2) NOT NULL
) PARTITION BY LIST (country);

CREATE TABLE users_us PARTITION OF users
    FOR VALUES IN ('US');

CREATE TABLE users_eu PARTITION OF users
    FOR VALUES IN ('UK', 'DE', 'FR');
```

**Hash Partitioning**:

```sql
CREATE TABLE events (
    event_id BIGSERIAL,
    user_id INTEGER NOT NULL,
    event_type VARCHAR(50),
    created_at TIMESTAMP
) PARTITION BY HASH (user_id);

CREATE TABLE events_0 PARTITION OF events
    FOR VALUES WITH (MODULUS 4, REMAINDER 0);

CREATE TABLE events_1 PARTITION OF events
    FOR VALUES WITH (MODULUS 4, REMAINDER 1);
```

### Sharding Key Selection

**Good Sharding Keys**:

- High cardinality (many unique values)
- Evenly distributed
- Frequently used in queries
- Rarely updated

**Examples**:

- ✅ user_id (high cardinality, even distribution)
- ✅ customer_id (natural grouping)
- ✅ tenant_id (multi-tenant apps)
- ❌ country (low cardinality, uneven)
- ❌ created_at (time-based hotspots)
- ❌ status (very low cardinality)

---

## 🔴 Advanced Level

### Consistent Hashing

**Problem**: Simple modulo hashing requires resharding all data when adding/removing servers.

**Solution**: Consistent hashing minimizes data movement.

**Algorithm**:

1. Hash both keys and servers onto a ring (0-2^32)
2. Key goes to first server clockwise on ring
3. Adding/removing server only affects adjacent keys

**Example**:

```
Ring: 0 -------- Server A -------- Server B -------- Server C -------- 0
      |            (100)              (200)              (300)           |
      
Key hash(user_123) = 150 → goes to Server B
Key hash(user_456) = 250 → goes to Server C

Add Server D at position 175:
Only keys between 150-175 move from B to D
```

### Resharding Strategies

**1. Stop-the-World**:

- Stop writes
- Redistribute data
- Resume writes
- Downtime: hours

**2. Dual-Write**:

- Write to both old and new shards
- Migrate data in background
- Switch reads to new shards
- Downtime: minutes

**3. Live Migration**:

- Copy data while serving traffic
- Track changes during copy
- Apply changes to new shard
- Atomic switchover
- Downtime: seconds

### Handling Hotspots

**Problem**: Uneven data or traffic distribution.

**Solutions**:

**1. Add More Shards**:

```
Before: Shard 1 (80% traffic), Shard 2 (20% traffic)
After: Shard 1 (40%), Shard 2 (20%), Shard 3 (40%)
```

**2. Split Hot Shard**:

```
Hot Shard (users 1-1000000)
→ Shard A (users 1-500000)
→ Shard B (users 500001-1000000)
```

**3. Use Composite Key**:

```
Instead of: shard_key = user_id
Use: shard_key = hash(user_id + timestamp)
```

---

## Best Practices

### 1. Partition Strategy

- Use range partitioning for time-series data
- Use hash partitioning for even distribution
- Use list partitioning for categorical data
- Create partitions proactively

### 2. Shard Key Design

- Choose immutable keys
- Avoid hotspots
- Consider query patterns
- Plan for growth

### 3. Cross-Shard Queries

- Minimize cross-shard joins
- Denormalize when necessary
- Use application-level aggregation
- Cache results

### 4. Monitoring

- Track shard size and growth
- Monitor query distribution
- Alert on imbalanced shards
- Plan resharding early

---

## Common Anti-Patterns

❌ **Wrong Partition Key**: Causes hotspots or uneven distribution
❌ **Too Many Partitions**: Overhead outweighs benefits
❌ **Cross-Shard Joins**: Performance nightmare
❌ **No Resharding Plan**: Can't handle growth
❌ **Ignoring Hotspots**: Some shards overloaded

---

## Summary

- **Partitioning** divides data within a database for performance
- **Sharding** distributes data across multiple databases for scale
- **Partition key selection** is critical for even distribution
- **Consistent hashing** minimizes data movement during resharding
- **Hotspots** must be identified and resolved
- **Cross-shard operations** should be minimized

---

## Further Reading

- "Designing Data-Intensive Applications" - Chapter 6
- PostgreSQL Partitioning: <https://www.postgresql.org/docs/current/ddl-partitioning.html>
- MongoDB Sharding: <https://docs.mongodb.com/manual/sharding/>

---

**Previous**: [← Replication](../05-replication-high-availability/lesson.md) | **Next**: [Caching →](../07-caching-performance/lesson.md)
