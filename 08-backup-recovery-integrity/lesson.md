# Backup, Recovery & Data Integrity

## Introduction

Backups are insurance against data loss from hardware failures, human errors, security breaches, and disasters. A robust backup and recovery strategy is essential for business continuity.

**Real-World Relevance**: GitLab lost 300GB of production data in 2017 due to inadequate backups. Proper backup strategies prevent catastrophic data loss.

---

## 🟢 Basic Level

### Backup Types

**1. Full Backup**:

- Complete copy of all data
- Slowest to create
- Fastest to restore
- Most storage space

**2. Incremental Backup**:

- Only changed data since last backup
- Fastest to create
- Slower to restore (need all incrementals)
- Least storage space

**3. Differential Backup**:

- Changed data since last full backup
- Medium creation time
- Medium restore time
- Medium storage space

### PostgreSQL Backup Methods

**pg_dump** (Logical Backup):

```bash
# Backup single database
pg_dump dbname > backup.sql

# Backup all databases
pg_dumpall > backup.sql

# Compressed backup
pg_dump -Fc dbname > backup.dump

# Restore
pg_restore -d dbname backup.dump
```

**pg_basebackup** (Physical Backup):

```bash
# Full backup
pg_basebackup -D /backup/location -Ft -z -P

# With WAL files
pg_basebackup -D /backup/location -X stream
```

---

## 🟡 Intermediate Level

### Point-in-Time Recovery (PITR)

**Setup**:

```sql
-- Enable WAL archiving
ALTER SYSTEM SET wal_level = replica;
ALTER SYSTEM SET archive_mode = on;
ALTER SYSTEM SET archive_command = 'cp %p /archive/%f';
```

**Recovery**:

```bash
# Restore base backup
tar -xzf base_backup.tar.gz -C /data

# Create recovery.conf
restore_command = 'cp /archive/%f %p'
recovery_target_time = '2024-01-20 14:30:00'

# Start PostgreSQL (enters recovery mode)
pg_ctl start
```

### Write-Ahead Logging (WAL)

**How WAL Works**:

1. Changes written to WAL first
2. WAL flushed to disk (durability)
3. Data pages updated later (performance)
4. Crash recovery replays WAL

**Benefits**:

- Durability guarantee
- Point-in-time recovery
- Replication support
- Faster writes (sequential I/O)

---

## 🔴 Advanced Level

### Backup Automation

**Strategy**:

- Daily full backups
- Hourly incremental backups
- Continuous WAL archiving
- Offsite replication
- Regular restore testing

### Data Integrity Checks

**Checksums**:

```sql
-- Enable checksums (requires initdb)
initdb --data-checksums

-- Verify checksums
SELECT datname, datcollate, datactype 
FROM pg_database;
```

**Consistency Checks**:

```sql
-- Check for corruption
SELECT * FROM pg_database WHERE datname = current_database();

-- Verify indexes
REINDEX DATABASE dbname;
```

---

## Best Practices

1. **3-2-1 Rule**: 3 copies, 2 different media, 1 offsite
2. **Test restores** regularly
3. **Automate backups** (cron, scheduled tasks)
4. **Monitor backup success**
5. **Encrypt backups** for security
6. **Document procedures**

---

## Summary

- **Full, incremental, differential** backups serve different needs
- **PITR** enables recovery to specific point in time
- **WAL** provides durability and recovery capability
- **Automation** ensures consistent backups
- **Testing** validates backup integrity
- **3-2-1 rule** provides redundancy

---

**Previous**: [← Caching](../07-caching-performance/lesson.md) | **Next**: [Security →](../09-security-compliance/lesson.md)
