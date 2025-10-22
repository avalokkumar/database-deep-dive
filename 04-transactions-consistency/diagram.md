# Transactions & Consistency - Diagrams

This file contains all visual diagrams for understanding transactions and consistency.

---

## 1. ACID Properties Overview

Visual representation of ACID properties.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "ACID Properties"
        A[Atomicity<br/>All or Nothing]
        C[Consistency<br/>Valid State]
        I[Isolation<br/>No Interference]
        D[Durability<br/>Permanent Changes]
        
        A -->|Ensures| Complete[Complete Success<br/>or<br/>Complete Rollback]
        
        C -->|Maintains| Rules[Business Rules<br/>Constraints<br/>Integrity]
        
        I -->|Provides| Concurrent[Concurrent Execution<br/>Appears Sequential]
        
        D -->|Guarantees| Persist[Changes Survive<br/>Crashes<br/>Power Loss]
    end
    
    style A fill:#2d5016
    style C fill:#1a3a5d
    style I fill:#5d3a1a
    style D fill:#3a5d1a
```

---

## 2. Two-Phase Commit Protocol

Sequence diagram showing distributed transaction coordination.

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant Coord as Coordinator
    participant DB1 as Database 1
    participant DB2 as Database 2
    participant DB3 as Database 3
    
    Note over Coord,DB3: Phase 1: Prepare
    
    Coord->>DB1: PREPARE
    Coord->>DB2: PREPARE
    Coord->>DB3: PREPARE
    
    activate DB1
    DB1->>DB1: Write to log
    DB1->>DB1: Acquire locks
    DB1-->>Coord: READY
    deactivate DB1
    
    activate DB2
    DB2->>DB2: Write to log
    DB2->>DB2: Acquire locks
    DB2-->>Coord: READY
    deactivate DB2
    
    activate DB3
    DB3->>DB3: Write to log
    DB3->>DB3: Acquire locks
    DB3-->>Coord: READY
    deactivate DB3
    
    Note over Coord,DB3: All participants ready
    
    Note over Coord,DB3: Phase 2: Commit
    
    Coord->>Coord: Write COMMIT to log
    
    Coord->>DB1: COMMIT
    Coord->>DB2: COMMIT
    Coord->>DB3: COMMIT
    
    activate DB1
    DB1->>DB1: Apply changes
    DB1->>DB1: Release locks
    DB1-->>Coord: DONE
    deactivate DB1
    
    activate DB2
    DB2->>DB2: Apply changes
    DB2->>DB2: Release locks
    DB2-->>Coord: DONE
    deactivate DB2
    
    activate DB3
    DB3->>DB3: Apply changes
    DB3->>DB3: Release locks
    DB3-->>Coord: DONE
    deactivate DB3
    
    Note over Coord,DB3: Transaction Complete
```

---

## 3. Transaction Isolation Levels

Comparison of isolation levels and what they prevent.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Isolation Levels"
        RU[Read Uncommitted<br/>Lowest Isolation]
        RC[Read Committed<br/>Default]
        RR[Repeatable Read<br/>Snapshot]
        S[Serializable<br/>Highest Isolation]
        
        RU -->|Prevents| RU_P[Nothing]
        RU -->|Allows| RU_A[Dirty Reads<br/>Non-Repeatable Reads<br/>Phantom Reads]
        
        RC -->|Prevents| RC_P[Dirty Reads]
        RC -->|Allows| RC_A[Non-Repeatable Reads<br/>Phantom Reads]
        
        RR -->|Prevents| RR_P[Dirty Reads<br/>Non-Repeatable Reads]
        RR -->|Allows| RR_A[Phantom Reads<br/>Write Skew]
        
        S -->|Prevents| S_P[All Anomalies]
        S -->|Allows| S_A[Nothing]
    end
    
    style RU fill:#5d1a3a
    style RC fill:#5d3a1a
    style RR fill:#3a5d1a
    style S fill:#2d5016
```

---

## 4. Deadlock Detection

Flowchart showing deadlock scenario and resolution.

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant T1 as Transaction 1
    participant R1 as Row 1
    participant R2 as Row 2
    participant T2 as Transaction 2
    participant DB as Database
    
    T1->>R1: LOCK (acquired)
    activate R1
    
    T2->>R2: LOCK (acquired)
    activate R2
    
    Note over T1,T2: Both have locks
    
    T1->>R2: REQUEST LOCK
    Note over T1,R2: Waiting...
    
    T2->>R1: REQUEST LOCK
    Note over T2,R1: Waiting...
    
    Note over T1,T2: DEADLOCK DETECTED!
    
    DB->>T2: ABORT (victim chosen)
    deactivate R2
    
    T1->>R2: LOCK (acquired)
    activate R2
    
    T1->>R1: UNLOCK
    deactivate R1
    T1->>R2: UNLOCK
    deactivate R2
    
    T1-->>DB: COMMIT
    
    T2->>DB: RETRY
```

---

## 5. MVCC Architecture

Multi-Version Concurrency Control visualization.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "MVCC Row Versions"
        V1["Version 1<br/>balance=500<br/>xmin=100<br/>xmax=105"]
        V2["Version 2<br/>balance=600<br/>xmin=105<br/>xmax=110"]
        V3["Version 3<br/>balance=550<br/>xmin=110<br/>xmax=NULL"]
        
        V1 -.->|Superseded| V2
        V2 -.->|Superseded| V3
    end
    
    subgraph "Transaction Views"
        T100[Transaction 100<br/>Started before all]
        T105[Transaction 105<br/>Started at 105]
        T110[Transaction 110<br/>Started at 110]
        T115[Transaction 115<br/>Started at 115]
        
        T100 -.->|Sees| V1
        T105 -.->|Sees| V1
        T110 -.->|Sees| V2
        T115 -.->|Sees| V3
    end
    
    style V1 fill:#5d3a1a
    style V2 fill:#3a5d1a
    style V3 fill:#2d5016
```

---

## 6. Pessimistic vs Optimistic Locking

Comparison of locking strategies.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Pessimistic Locking"
        P1[Read Data]
        P2[Acquire Lock]
        P3[Modify Data]
        P4[Release Lock]
        
        P1 --> P2
        P2 -->|Others Wait| P3
        P3 --> P4
        
        P_Note[Pros: Prevents conflicts<br/>Cons: Reduced concurrency]
    end
    
    subgraph "Optimistic Locking"
        O1[Read Data + Version]
        O2[Modify Data]
        O3[Check Version]
        O4{Version<br/>Matches?}
        O5[Commit]
        O6[Retry]
        
        O1 --> O2
        O2 --> O3
        O3 --> O4
        O4 -->|Yes| O5
        O4 -->|No| O6
        O6 --> O1
        
        O_Note[Pros: High concurrency<br/>Cons: Retry overhead]
    end
    
    style P2 fill:#5d1a3a
    style O5 fill:#2d5016
```

---

## 7. Read Anomalies

Visual representation of different read anomalies.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Dirty Read"
        DR1[T1: UPDATE balance=1000]
        DR2[T2: READ balance → 1000]
        DR3[T1: ROLLBACK]
        DR4[T2: Uses wrong value!]
        
        DR1 --> DR2
        DR2 --> DR3
        DR3 --> DR4
    end
    
    subgraph "Non-Repeatable Read"
        NR1[T1: READ balance → 500]
        NR2[T2: UPDATE balance=600]
        NR3[T2: COMMIT]
        NR4[T1: READ balance → 600]
        NR5[T1: Different value!]
        
        NR1 --> NR2
        NR2 --> NR3
        NR3 --> NR4
        NR4 --> NR5
    end
    
    subgraph "Phantom Read"
        PR1[T1: COUNT rows → 5]
        PR2[T2: INSERT new row]
        PR3[T2: COMMIT]
        PR4[T1: COUNT rows → 6]
        PR5[T1: Phantom row!]
        
        PR1 --> PR2
        PR2 --> PR3
        PR3 --> PR4
        PR4 --> PR5
    end
    
    style DR4 fill:#5d1a3a
    style NR5 fill:#5d3a1a
    style PR5 fill:#3a5d1a
```

---

## 8. Transaction State Machine

State transitions during transaction lifecycle.

```mermaid
%%{init: {'theme':'dark'}}%%
stateDiagram-v2
    [*] --> Active: BEGIN
    
    Active --> PartiallyCommitted: COMMIT issued
    Active --> Failed: Error/ROLLBACK
    
    PartiallyCommitted --> Committed: Write to disk
    PartiallyCommitted --> Failed: Disk error
    
    Failed --> Aborted: Rollback complete
    
    Committed --> [*]: Transaction complete
    Aborted --> [*]: Transaction complete
    
    note right of Active
        Executing operations
        Acquiring locks
    end note
    
    note right of PartiallyCommitted
        Waiting for durability
        Flushing to disk
    end note
    
    note right of Committed
        Changes permanent
        Locks released
    end note
    
    note right of Aborted
        Changes undone
        Locks released
    end note
```

---

## 9. Write Skew Anomaly

Demonstrates write skew problem and solution.

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant T1 as Transaction 1<br/>(Dr. Alice)
    participant DB as Database
    participant T2 as Transaction 2<br/>(Dr. Bob)
    
    Note over T1,T2: Rule: At least 1 doctor on call
    
    T1->>DB: BEGIN
    T2->>DB: BEGIN
    
    T1->>DB: SELECT COUNT(*) WHERE on_duty=true
    DB-->>T1: 2 doctors
    
    T2->>DB: SELECT COUNT(*) WHERE on_duty=true
    DB-->>T2: 2 doctors
    
    Note over T1,T2: Both see 2 doctors, think it's safe
    
    T1->>DB: UPDATE SET on_duty=false WHERE doctor='Alice'
    T2->>DB: UPDATE SET on_duty=false WHERE doctor='Bob'
    
    T1->>DB: COMMIT
    T2->>DB: COMMIT
    
    Note over T1,T2: Result: 0 doctors on call!<br/>Constraint violated!
    
    rect rgb(93, 26, 58)
        Note over T1,T2: Solution: Use SERIALIZABLE isolation<br/>or explicit locking
    end
```

---

## 10. Saga Pattern for Distributed Transactions

Alternative to 2PC for microservices.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Saga Pattern"
        S1[Service 1:<br/>Reserve Inventory]
        S2[Service 2:<br/>Process Payment]
        S3[Service 3:<br/>Ship Order]
        
        S1 -->|Success| S2
        S2 -->|Success| S3
        S3 -->|Success| Done[Order Complete]
        
        S3 -->|Failure| C2[Compensate:<br/>Refund Payment]
        C2 --> C1[Compensate:<br/>Release Inventory]
        C1 --> Failed[Order Failed]
    end
    
    subgraph "Event Log"
        E1[Event: Inventory Reserved]
        E2[Event: Payment Processed]
        E3[Event: Shipping Failed]
        E4[Event: Payment Refunded]
        E5[Event: Inventory Released]
        
        S1 -.-> E1
        S2 -.-> E2
        S3 -.-> E3
        C2 -.-> E4
        C1 -.-> E5
    end
    
    style Done fill:#2d5016
    style Failed fill:#5d1a3a
```

---

## Summary

These diagrams illustrate:
1. **ACID properties** and their guarantees
2. **Two-phase commit** protocol for distributed transactions
3. **Isolation levels** and anomaly prevention
4. **Deadlock detection** and resolution
5. **MVCC** multi-version architecture
6. **Locking strategies** comparison
7. **Read anomalies** visualization
8. **Transaction state machine** lifecycle
9. **Write skew** problem and solution
10. **Saga pattern** for microservices

Use these diagrams to understand transaction behavior and consistency guarantees.

---

**Related**: [Lesson Content](lesson.md) | [Code Examples](examples/)
