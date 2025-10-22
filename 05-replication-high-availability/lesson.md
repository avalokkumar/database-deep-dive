# Replication & High Availability

## Introduction

Replication is the process of copying and maintaining database objects in multiple database servers. It's essential for high availability, disaster recovery, load distribution, and geographic distribution. Understanding replication strategies is critical for building resilient systems.

**Real-World Relevance**: Netflix uses multi-region replication to ensure 99.99% availability. When AWS us-east-1 went down in 2017, companies with proper replication strategies stayed online while others faced hours of downtime.

---

## 🟢 Basic Level

### What is Replication?

Replication creates and maintains copies of data across multiple servers. Changes made to the primary database are propagated to replica databases.

**Benefits**:
- **High Availability**: If primary fails, replica takes over
- **Load Distribution**: Read queries distributed across replicas
- **Disaster Recovery**: Geographic redundancy
- **Backup**: Replicas can be used for backups without impacting primary

### Master-Slave (Primary-Replica) Replication

**Architecture**: One primary server handles writes, multiple replicas handle reads.

```
Primary (Master)
    ├─> Replica 1 (Read-only)
    ├─> Replica 2 (Read-only)
    └─> Replica 3 (Read-only)
```

**How It Works**:
1. Application writes to primary
2. Primary logs changes to WAL (Write-Ahead Log)
3. Replicas stream WAL and apply changes
4. Application reads from replicas

**Use Cases**:
- Read-heavy workloads (90% reads, 10% writes)
- Reporting and analytics on replicas
- Geographic distribution

### Synchronous vs Asynchronous Replication

**Synchronous Replication**:
- Primary waits for replica acknowledgment before committing
- Strong consistency guarantee
- Higher latency
- Lower throughput

**Asynchronous Replication**:
- Primary commits immediately without waiting
- Eventual consistency
- Lower latency
- Higher throughput
- Risk of data loss if primary fails

**Semi-Synchronous** (Hybrid):
- Wait for at least one replica
- Balance between consistency and performance

---

## 🟡 Intermediate Level

### PostgreSQL Streaming Replication

**Setup Steps**:

1. **Configure Primary**:
```sql
-- postgresql.conf
wal_level = replica
max_wal_senders = 10
wal_keep_size = 1GB
synchronous_commit = on

-- pg_hba.conf
host replication replicator 192.168.1.0/24 md5
```

2. **Create Replication User**:
```sql
CREATE USER replicator WITH REPLICATION ENCRYPTED PASSWORD 'password';
```

3. **Configure Replica**:
```bash
# Stop replica
pg_basebackup -h primary_host -D /var/lib/postgresql/data -U replicator -P -v

# Create standby.signal
touch /var/lib/postgresql/data/standby.signal

# Configure postgresql.conf
primary_conninfo = 'host=primary_host port=5432 user=replicator password=password'
```

### Monitoring Replication Lag

**Replication Lag**: Time difference between primary and replica.

```sql
-- On Primary: Check replication status
SELECT 
    client_addr,
    state,
    sent_lsn,
    write_lsn,
    flush_lsn,
    replay_lsn,
    sync_state,
    pg_wal_lsn_diff(sent_lsn, replay_lsn) AS lag_bytes
FROM pg_stat_replication;

-- On Replica: Check lag
SELECT 
    now() - pg_last_xact_replay_timestamp() AS replication_lag;
```

**Acceptable Lag**:
- < 1 second: Excellent
- 1-5 seconds: Good
- 5-30 seconds: Acceptable for some workloads
- > 30 seconds: Investigate

### Failover Strategies

**Manual Failover**:
1. Verify primary is down
2. Promote replica to primary
3. Update application connection strings
4. Reconfigure other replicas

**Automatic Failover** (with tools like Patroni, repmgr):
1. Health check detects primary failure
2. Consensus algorithm elects new primary
3. Automatic promotion
4. DNS/VIP update
5. Other replicas follow new primary

**Failover Time**:
- Detection: 5-30 seconds
- Promotion: 5-10 seconds
- DNS propagation: 0-60 seconds
- Total: 10-100 seconds

---

## 🔴 Advanced Level

### Multi-Master Replication

**Architecture**: Multiple servers accept writes simultaneously.

**Conflict Resolution Strategies**:

1. **Last Write Wins (LWW)**:
```
Server A: UPDATE users SET name='Alice' WHERE id=1 AT 10:00:01
Server B: UPDATE users SET name='Alicia' WHERE id=1 AT 10:00:02
Result: name='Alicia' (later timestamp wins)
```

2. **Version Vectors**:
```
Server A: {A:1, B:0} → {A:2, B:0}
Server B: {A:1, B:0} → {A:1, B:1}
Conflict detected: {A:2, B:0} vs {A:1, B:1}
```

3. **Application-Level Resolution**:
- Present both versions to user
- Use business logic to merge
- Custom conflict handlers

**Challenges**:
- Write conflicts
- Increased complexity
- Potential data inconsistency
- Higher operational overhead

### Leaderless Replication (Dynamo-style)

**Quorum Reads and Writes**:
- N = Total replicas
- W = Write quorum (must acknowledge write)
- R = Read quorum (must read from)
- Rule: W + R > N ensures consistency

**Example** (N=5, W=3, R=3):
```
Write to 5 nodes, wait for 3 ACKs
Read from 5 nodes, wait for 3 responses
At least 1 node has latest data (3+3 > 5)
```

**Hinted Handoff**:
- If node is down, write to another node temporarily
- When node recovers, transfer pending writes

**Read Repair**:
- During read, detect stale data
- Update stale replicas in background

### Consistency Models

**Strong Consistency**:
- All replicas always have same data
- Synchronous replication
- Lower availability

**Eventual Consistency**:
- Replicas converge over time
- Asynchronous replication
- Higher availability

**Causal Consistency**:
- Causally related operations seen in order
- Independent operations can be reordered

**Read-Your-Writes Consistency**:
- User sees their own writes immediately
- May not see other users' writes immediately

---

## Best Practices

### 1. Replication Strategy
- Use async replication for read replicas
- Use sync replication for critical data
- Monitor replication lag continuously
- Plan for failover scenarios

### 2. Connection Management
```python
# Read/write splitting
def get_connection(read_only=False):
    if read_only:
        return connect_to_replica()
    else:
        return connect_to_primary()

# Usage
write_conn = get_connection(read_only=False)
read_conn = get_connection(read_only=True)
```

### 3. Failover Planning
- Document failover procedures
- Test failover regularly (chaos engineering)
- Automate where possible
- Monitor continuously

### 4. Capacity Planning
- Replicas need same capacity as primary
- Account for replication lag under load
- Plan for peak traffic

---

## Common Anti-Patterns

❌ **Reading from Lagging Replica**: Showing stale data to users
❌ **No Failover Plan**: Manual, error-prone recovery
❌ **Ignoring Replication Lag**: Not monitoring or alerting
❌ **Single Region**: No geographic redundancy
❌ **Undersized Replicas**: Can't handle traffic during failover

---

## Summary

- **Master-slave replication** is most common pattern for read scaling
- **Synchronous replication** ensures consistency but impacts performance
- **Asynchronous replication** provides better performance with eventual consistency
- **Replication lag** must be monitored and managed
- **Failover** should be automated and tested regularly
- **Multi-master** and **leaderless** replication solve different problems with added complexity

---

## Further Reading

- PostgreSQL Replication: https://www.postgresql.org/docs/current/high-availability.html
- "Designing Data-Intensive Applications" - Chapter 5
- MySQL Replication: https://dev.mysql.com/doc/refman/8.0/en/replication.html

---

**Previous**: [← Transactions](../04-transactions-consistency/lesson.md) | **Next**: [Sharding →](../06-sharding-partitioning/lesson.md)
