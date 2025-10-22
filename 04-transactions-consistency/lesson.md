# Transactions & Consistency

## Introduction

Transactions are the foundation of data integrity in databases. They ensure that a series of operations either all succeed or all fail together, maintaining consistency even in the face of failures, concurrent access, and system crashes. Understanding transactions is critical for building reliable applications.

**Real-World Relevance**: Banking systems process billions of transactions daily. A single bug in transaction handling could result in money appearing or disappearing. Companies like Stripe and PayPal rely on ACID transactions to ensure financial accuracy.

---

## 🟢 Basic Level

### What is a Transaction?

A transaction is a sequence of database operations that are treated as a single unit of work. All operations must succeed for the transaction to commit; if any operation fails, the entire transaction rolls back.

**Example: Bank Transfer**

```sql
BEGIN;
UPDATE accounts SET balance = balance - 100 WHERE account_id = 1;  -- Debit
UPDATE accounts SET balance = balance + 100 WHERE account_id = 2;  -- Credit
COMMIT;
```

If either UPDATE fails, both are rolled back - money doesn't disappear or appear from nowhere.

### ACID Properties

**A - Atomicity**: All or nothing

- Transaction either completes fully or has no effect
- No partial updates visible

**C - Consistency**: Valid state to valid state

- Database constraints maintained
- Business rules enforced

**I - Isolation**: Concurrent transactions don't interfere

- Transactions appear to run sequentially
- Prevents dirty reads, lost updates

**D - Durability**: Committed changes persist

- Survives system crashes
- Written to non-volatile storage

### Transaction Commands

**BEGIN/START TRANSACTION**: Start a transaction

```sql
BEGIN;
-- or
START TRANSACTION;
```

**COMMIT**: Save all changes

```sql
COMMIT;
```

**ROLLBACK**: Undo all changes

```sql
ROLLBACK;
```

**SAVEPOINT**: Create checkpoint within transaction

```sql
BEGIN;
UPDATE accounts SET balance = balance - 100 WHERE account_id = 1;
SAVEPOINT after_debit;
UPDATE accounts SET balance = balance + 100 WHERE account_id = 2;
-- If this fails, can rollback to savepoint
ROLLBACK TO SAVEPOINT after_debit;
COMMIT;
```

### Simple Transaction Example

```sql
-- Transfer money between accounts
BEGIN;

-- Check source account balance
SELECT balance FROM accounts WHERE account_id = 1 FOR UPDATE;
-- Result: 500

-- Debit source account
UPDATE accounts SET balance = balance - 100 WHERE account_id = 1;

-- Credit destination account
UPDATE accounts SET balance = balance + 100 WHERE account_id = 2;

-- Verify total is unchanged (consistency check)
SELECT SUM(balance) FROM accounts WHERE account_id IN (1, 2);

COMMIT;
```

---

## 🟡 Intermediate Level

### Transaction Isolation Levels

Isolation levels control how transactions interact with each other. Higher isolation = more consistency but less concurrency.

#### 1. Read Uncommitted (Lowest Isolation)

**Allows**: Dirty reads
**Prevents**: Nothing
**Use Case**: Rarely used, only for approximate results

```sql
SET TRANSACTION ISOLATION LEVEL READ UNCOMMITTED;
BEGIN;
SELECT * FROM accounts;  -- May see uncommitted changes from other transactions
COMMIT;
```

#### 2. Read Committed (Default in PostgreSQL)

**Allows**: Non-repeatable reads
**Prevents**: Dirty reads
**Use Case**: Most applications

```sql
SET TRANSACTION ISOLATION LEVEL READ COMMITTED;
BEGIN;
SELECT balance FROM accounts WHERE account_id = 1;  -- 500
-- Another transaction updates and commits
SELECT balance FROM accounts WHERE account_id = 1;  -- 600 (changed!)
COMMIT;
```

#### 3. Repeatable Read

**Allows**: Phantom reads
**Prevents**: Dirty reads, non-repeatable reads
**Use Case**: Reports, analytics

```sql
SET TRANSACTION ISOLATION LEVEL REPEATABLE READ;
BEGIN;
SELECT balance FROM accounts WHERE account_id = 1;  -- 500
-- Another transaction updates and commits
SELECT balance FROM accounts WHERE account_id = 1;  -- Still 500 (snapshot)
COMMIT;
```

#### 4. Serializable (Highest Isolation)

**Allows**: Nothing
**Prevents**: All anomalies
**Use Case**: Critical financial transactions

```sql
SET TRANSACTION ISOLATION LEVEL SERIALIZABLE;
BEGIN;
SELECT SUM(balance) FROM accounts;
-- Guaranteed no other transaction can modify accounts
COMMIT;
```

### Locking Mechanisms

#### Pessimistic Locking

Acquire locks before accessing data.

```sql
BEGIN;
-- Lock row for update
SELECT * FROM accounts WHERE account_id = 1 FOR UPDATE;
-- Other transactions must wait
UPDATE accounts SET balance = balance - 100 WHERE account_id = 1;
COMMIT;
```

**Lock Types**:

- `FOR UPDATE`: Exclusive lock (write)
- `FOR SHARE`: Shared lock (read)
- `FOR NO KEY UPDATE`: Allow foreign key checks
- `FOR KEY SHARE`: Weakest lock

#### Optimistic Locking

Check for conflicts before committing.

```sql
-- Add version column
ALTER TABLE accounts ADD COLUMN version INTEGER DEFAULT 0;

-- Read with version
SELECT balance, version FROM accounts WHERE account_id = 1;
-- Result: balance=500, version=5

-- Update with version check
UPDATE accounts 
SET balance = 400, version = version + 1
WHERE account_id = 1 AND version = 5;

-- If 0 rows updated, someone else modified it
```

### Deadlocks

**Definition**: Two or more transactions waiting for each other to release locks.

**Example**:

```
Transaction 1:
BEGIN;
UPDATE accounts SET balance = balance - 100 WHERE account_id = 1;  -- Locks row 1
-- Waiting for lock on row 2...
UPDATE accounts SET balance = balance + 100 WHERE account_id = 2;

Transaction 2:
BEGIN;
UPDATE accounts SET balance = balance - 50 WHERE account_id = 2;   -- Locks row 2
-- Waiting for lock on row 1...
UPDATE accounts SET balance = balance + 50 WHERE account_id = 1;

Result: DEADLOCK! Database will abort one transaction.
```

**Prevention**:

1. Always acquire locks in same order
2. Keep transactions short
3. Use appropriate isolation level
4. Retry on deadlock

### Read Anomalies

#### Dirty Read

Reading uncommitted changes from another transaction.

```
Transaction 1:
BEGIN;
UPDATE accounts SET balance = 1000 WHERE account_id = 1;
-- Not committed yet

Transaction 2:
BEGIN;
SELECT balance FROM accounts WHERE account_id = 1;  -- Sees 1000 (dirty!)
COMMIT;

Transaction 1:
ROLLBACK;  -- Change undone, but Transaction 2 saw it
```

#### Non-Repeatable Read

Same query returns different results within transaction.

```
Transaction 1:
BEGIN;
SELECT balance FROM accounts WHERE account_id = 1;  -- 500

Transaction 2:
BEGIN;
UPDATE accounts SET balance = 600 WHERE account_id = 1;
COMMIT;

Transaction 1:
SELECT balance FROM accounts WHERE account_id = 1;  -- 600 (changed!)
COMMIT;
```

#### Phantom Read

New rows appear in query results.

```
Transaction 1:
BEGIN;
SELECT COUNT(*) FROM accounts WHERE balance > 1000;  -- 5 rows

Transaction 2:
BEGIN;
INSERT INTO accounts (balance) VALUES (2000);
COMMIT;

Transaction 1:
SELECT COUNT(*) FROM accounts WHERE balance > 1000;  -- 6 rows (phantom!)
COMMIT;
```

---

## 🔴 Advanced Level

### MVCC (Multi-Version Concurrency Control)

**How It Works**:

- Each transaction sees a snapshot of the database
- Multiple versions of rows coexist
- Readers don't block writers, writers don't block readers

**Implementation**:

```
Row versions:
account_id=1, balance=500, xmin=100, xmax=NULL  (visible to txn >= 100)
account_id=1, balance=600, xmin=105, xmax=NULL  (visible to txn >= 105)

Transaction 100: Sees balance=500
Transaction 105: Sees balance=600
Transaction 103: Sees balance=500 (snapshot isolation)
```

**Benefits**:

- High concurrency
- No read locks needed
- Consistent snapshots

**Costs**:

- Storage overhead (old versions)
- VACUUM needed to clean up
- Write conflicts possible

### Two-Phase Commit (2PC)

**Purpose**: Coordinate distributed transactions across multiple databases.

**Phases**:

**Phase 1: Prepare**

```
Coordinator → Participant 1: PREPARE
Coordinator → Participant 2: PREPARE

Participant 1 → Coordinator: READY
Participant 2 → Coordinator: READY
```

**Phase 2: Commit**

```
Coordinator → Participant 1: COMMIT
Coordinator → Participant 2: COMMIT

Participant 1 → Coordinator: DONE
Participant 2 → Coordinator: DONE
```

**Failure Handling**:

- If any participant votes NO: ABORT all
- If coordinator crashes: Participants must wait (blocking protocol)
- If participant crashes after PREPARE: Must complete on recovery

### Distributed Transactions

**Challenges**:

- Network partitions
- Partial failures
- Latency
- CAP theorem constraints

**Alternatives to 2PC**:

**Saga Pattern**:

```
Service 1: Reserve inventory → Success
Service 2: Process payment → Success
Service 3: Ship order → Failure

Compensating transactions:
Service 2: Refund payment
Service 1: Release inventory
```

**Event Sourcing**:

- Store events, not state
- Replay events to rebuild state
- Natural audit trail

### Advanced Isolation Techniques

**Snapshot Isolation**:

```sql
BEGIN TRANSACTION ISOLATION LEVEL REPEATABLE READ;
-- See consistent snapshot throughout transaction
SELECT * FROM accounts;  -- Snapshot at BEGIN time
-- Other transactions can commit changes
SELECT * FROM accounts;  -- Still same snapshot
COMMIT;
```

**Serializable Snapshot Isolation (SSI)**:

```sql
BEGIN TRANSACTION ISOLATION LEVEL SERIALIZABLE;
-- PostgreSQL uses SSI
-- Detects conflicts that would violate serializability
-- Aborts transaction if conflict detected
COMMIT;
```

### Write Skew Anomaly

**Problem**: Two transactions read overlapping data and make decisions based on it, but their writes conflict.

**Example**:

```
Rule: At least one doctor must be on call

Transaction 1 (Dr. Alice):
BEGIN;
SELECT COUNT(*) FROM on_call WHERE on_duty = true;  -- 2 doctors
UPDATE on_call SET on_duty = false WHERE doctor = 'Alice';
COMMIT;

Transaction 2 (Dr. Bob):
BEGIN;
SELECT COUNT(*) FROM on_call WHERE on_duty = true;  -- 2 doctors
UPDATE on_call SET on_duty = false WHERE doctor = 'Bob';
COMMIT;

Result: 0 doctors on call! (Constraint violated)
```

**Solution**: Use SERIALIZABLE isolation or explicit locking.

---

## Best Practices

### 1. Transaction Design

- Keep transactions short
- Minimize locked resources
- Avoid user interaction within transactions
- Use appropriate isolation level

### 2. Error Handling

```sql
BEGIN;
SAVEPOINT before_update;

UPDATE accounts SET balance = balance - 100 WHERE account_id = 1;

-- Check for errors
IF (SELECT balance FROM accounts WHERE account_id = 1) < 0 THEN
    ROLLBACK TO SAVEPOINT before_update;
    RAISE EXCEPTION 'Insufficient funds';
END IF;

COMMIT;
```

### 3. Deadlock Prevention

- Acquire locks in consistent order
- Use timeouts
- Implement retry logic
- Keep transactions short

### 4. Performance

- Use READ COMMITTED for most cases
- Only use SERIALIZABLE when necessary
- Batch operations when possible
- Monitor lock contention

---

## Common Anti-Patterns

❌ **Long-Running Transactions**: Holding locks for extended periods
❌ **Nested Transactions**: Not properly handling savepoints
❌ **Ignoring Deadlocks**: Not implementing retry logic
❌ **Wrong Isolation Level**: Using SERIALIZABLE everywhere
❌ **Autocommit in Loops**: Each statement is a transaction
❌ **No Error Handling**: Not catching and handling transaction failures

---

## Summary

- **Transactions** ensure atomicity, consistency, isolation, and durability (ACID)
- **Isolation levels** balance consistency and concurrency
- **Locking** prevents conflicts but can cause deadlocks
- **MVCC** enables high concurrency without read locks
- **2PC** coordinates distributed transactions but has limitations
- **Proper transaction design** is critical for performance and correctness

---

## Further Reading

- "Designing Data-Intensive Applications" - Chapter 7
- PostgreSQL Transaction Isolation: <https://www.postgresql.org/docs/current/transaction-iso.html>
- "Transaction Processing" by Jim Gray and Andreas Reuter

---

**Previous**: [← Indexing](../03-indexing-query-optimization/lesson.md) | **Next**: [Replication →](../05-replication-high-availability/lesson.md)
