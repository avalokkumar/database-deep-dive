# Operations & Tooling

## Introduction

Database operations encompass monitoring, maintenance, migrations, scaling, and automation. Proper operational practices ensure reliability, performance, and smooth evolution of database systems.

**Real-World Relevance**: Stripe processes billions of dollars in payments with zero-downtime deployments. Proper operational tooling enables continuous delivery without service interruptions.

---

## 🟢 Basic Level

### Schema Migrations

**Tools**:
- **Flyway**: Version-based migrations
- **Liquibase**: XML/YAML migrations
- **Alembic**: Python migrations
- **migrate**: Go migrations

**Example (Flyway)**:
```sql
-- V1__create_users_table.sql
CREATE TABLE users (
    user_id SERIAL PRIMARY KEY,
    username VARCHAR(255) NOT NULL,
    email VARCHAR(255) UNIQUE NOT NULL
);

-- V2__add_created_at.sql
ALTER TABLE users ADD COLUMN created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;

-- V3__add_index_email.sql
CREATE INDEX idx_users_email ON users(email);
```

### Monitoring Metrics

**Key Metrics**:
- **Query Latency**: p50, p95, p99
- **Throughput**: Queries per second
- **Connection Count**: Active connections
- **Cache Hit Ratio**: Buffer pool efficiency
- **Replication Lag**: Replica delay
- **Disk Usage**: Storage capacity
- **Error Rate**: Failed queries

**PostgreSQL Monitoring**:
```sql
-- Active queries
SELECT pid, usename, state, query, now() - query_start AS duration
FROM pg_stat_activity
WHERE state != 'idle'
ORDER BY duration DESC;

-- Database size
SELECT pg_size_pretty(pg_database_size(current_database()));

-- Table sizes
SELECT schemaname, tablename, pg_size_pretty(pg_total_relation_size(schemaname||'.'||tablename))
FROM pg_tables
ORDER BY pg_total_relation_size(schemaname||'.'||tablename) DESC
LIMIT 10;

-- Cache hit ratio
SELECT 
    sum(heap_blks_read) as heap_read,
    sum(heap_blks_hit) as heap_hit,
    sum(heap_blks_hit) / (sum(heap_blks_hit) + sum(heap_blks_read)) as ratio
FROM pg_statio_user_tables;
```

---

## 🟡 Intermediate Level

### Scaling Strategies

**Vertical Scaling**:
- Add more CPU, RAM, storage
- Simple but limited
- Downtime required
- Cost increases exponentially

**Horizontal Scaling**:
- Add more servers
- Read replicas for reads
- Sharding for writes
- More complex but unlimited

### Zero-Downtime Deployments

**Blue-Green Deployment**:
1. Deploy to green environment
2. Test green environment
3. Switch traffic to green
4. Keep blue as rollback

**Rolling Deployment**:
1. Update one replica at a time
2. Verify health
3. Continue to next replica
4. Update primary last

**Schema Changes**:
```sql
-- Step 1: Add column (nullable)
ALTER TABLE users ADD COLUMN phone VARCHAR(20);

-- Step 2: Deploy code that writes to new column

-- Step 3: Backfill data
UPDATE users SET phone = old_phone WHERE phone IS NULL;

-- Step 4: Add constraint
ALTER TABLE users ALTER COLUMN phone SET NOT NULL;

-- Step 5: Drop old column
ALTER TABLE users DROP COLUMN old_phone;
```

---

## 🔴 Advanced Level

### Automated Failover

**Tools**:
- **Patroni**: HA for PostgreSQL
- **Orchestrator**: MySQL failover
- **Redis Sentinel**: Redis HA

**Patroni Configuration**:
```yaml
scope: postgres-cluster
namespace: /service/
name: node1

restapi:
  listen: 0.0.0.0:8008
  connect_address: node1:8008

etcd:
  host: etcd:2379

bootstrap:
  dcs:
    ttl: 30
    loop_wait: 10
    retry_timeout: 10
    maximum_lag_on_failover: 1048576

postgresql:
  listen: 0.0.0.0:5432
  connect_address: node1:5432
  data_dir: /var/lib/postgresql/data
  authentication:
    replication:
      username: replicator
      password: rep_password
```

### Disaster Recovery Drills

**Procedure**:
1. Schedule regular drills (quarterly)
2. Simulate failures (primary down, datacenter loss)
3. Measure recovery time (RTO)
4. Verify data integrity (RPO)
5. Document lessons learned
6. Update runbooks

**Metrics**:
- **RTO** (Recovery Time Objective): How long to restore service
- **RPO** (Recovery Point Objective): How much data loss acceptable

---

## Best Practices

### 1. Monitoring
- Set up alerts for critical metrics
- Use dashboards (Grafana, Datadog)
- Log slow queries
- Track trends over time

### 2. Maintenance
- Regular VACUUM (PostgreSQL)
- Index maintenance
- Statistics updates (ANALYZE)
- Log rotation

### 3. Capacity Planning
- Monitor growth trends
- Plan for 2x current capacity
- Test at peak load
- Have scaling plan ready

### 4. Documentation
- Runbooks for common issues
- Architecture diagrams
- Disaster recovery procedures
- On-call playbooks

---

## Common Tools

**Monitoring**:
- Prometheus + Grafana
- Datadog
- New Relic
- pganalyze (PostgreSQL)

**Migration**:
- Flyway
- Liquibase
- Alembic
- gh-ost (GitHub)

**Backup**:
- pgBackRest
- Barman
- WAL-G

**High Availability**:
- Patroni
- repmgr
- Orchestrator

---

## Summary

- **Schema migrations** enable safe database evolution
- **Monitoring** provides visibility into database health
- **Scaling** strategies handle growth
- **Zero-downtime deployments** maintain availability
- **Automated failover** ensures high availability
- **Disaster recovery drills** validate backup procedures
- **Proper tooling** reduces operational burden

---

## Further Reading

- "Database Reliability Engineering" by Laine Campbell
- PostgreSQL Administration: https://www.postgresql.org/docs/current/admin.html
- Flyway Documentation: https://flywaydb.org/documentation/

---

**Previous**: [← Security](../09-security-compliance/lesson.md) | **Complete**: All topics covered!
