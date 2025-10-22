# Backup, Recovery & Data Integrity - Diagrams

This file contains all visual diagrams for understanding backup and recovery strategies.

---

## 1. Backup Types Comparison

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Full Backup"
        FB_Data[All Data<br/>100GB]
        FB_Backup[Full Backup<br/>100GB<br/>Time: 2 hours]
        
        FB_Data --> FB_Backup
        
        FB_Note[✅ Fast restore<br/>❌ Slow backup<br/>❌ Most storage]
    end
    
    subgraph "Incremental Backup"
        IB_Full[Full Backup<br/>100GB<br/>Sunday]
        IB_Mon[Incremental<br/>5GB<br/>Monday]
        IB_Tue[Incremental<br/>3GB<br/>Tuesday]
        IB_Wed[Incremental<br/>4GB<br/>Wednesday]
        
        IB_Full --> IB_Mon
        IB_Mon --> IB_Tue
        IB_Tue --> IB_Wed
        
        IB_Note[✅ Fast backup<br/>❌ Slow restore<br/>✅ Least storage]
    end
    
    subgraph "Differential Backup"
        DF_Full[Full Backup<br/>100GB<br/>Sunday]
        DF_Mon[Differential<br/>5GB<br/>Monday]
        DF_Tue[Differential<br/>8GB<br/>Tuesday]
        DF_Wed[Differential<br/>12GB<br/>Wednesday]
        
        DF_Full -.-> DF_Mon
        DF_Full -.-> DF_Tue
        DF_Full -.-> DF_Wed
        
        DF_Note[✅ Medium backup<br/>✅ Medium restore<br/>✅ Medium storage]
    end
    
    style FB_Backup fill:#2d5016
    style IB_Wed fill:#1a3a5d
    style DF_Wed fill:#5d3a1a
```

---

## 2. Point-in-Time Recovery (PITR)

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant Admin
    participant Backup as Base Backup
    participant WAL as WAL Archive
    participant DB as Database
    
    Note over Admin,DB: Normal Operation
    
    Admin->>Backup: Take base backup (Sunday)
    Backup-->>Admin: Backup complete
    
    DB->>WAL: Archive WAL continuously
    
    Note over Admin,DB: Data Corruption at 14:30
    
    Admin->>Admin: Detect corruption at 15:00
    
    Note over Admin,DB: Recovery Process
    
    Admin->>DB: Stop database
    Admin->>DB: Restore base backup
    Admin->>WAL: Apply WAL until 14:29
    Admin->>DB: Start database
    
    Note over Admin,DB: Recovered to 14:29 (before corruption)
```

---

## 3. Write-Ahead Logging (WAL)

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "WAL Process"
        Write[Write Request]
        WAL[Write-Ahead Log<br/>Sequential Write]
        Buffer[Buffer Pool<br/>In-Memory]
        Disk[(Disk<br/>Data Files)]
        
        Write -->|1. Log change| WAL
        WAL -->|2. Flush to disk| WAL_Disk[(WAL Files)]
        Write -->|3. Update buffer| Buffer
        Buffer -.->|4. Async flush| Disk
        
        Checkpoint[Checkpoint Process]
        Checkpoint -.->|Periodic| Buffer
        
        Recovery[Recovery Process]
        WAL_Disk -.->|Replay on crash| Recovery
    end
    
    style WAL fill:#2d5016
    style WAL_Disk fill:#1a3a5d
    style Recovery fill:#5d3a1a
```

---

## 4. 3-2-1 Backup Rule

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "3-2-1 Backup Strategy"
        Primary[(Primary Data<br/>Production Server)]
        
        Copy1[(Copy 1<br/>Local Disk)]
        Copy2[(Copy 2<br/>NAS/SAN)]
        Copy3[(Copy 3<br/>Cloud/Offsite)]
        
        Primary -->|Backup| Copy1
        Primary -->|Backup| Copy2
        Primary -->|Backup| Copy3
        
        Note1[3 Copies of Data]
        Note2[2 Different Media Types<br/>Disk + Cloud]
        Note3[1 Copy Offsite]
    end
    
    style Primary fill:#2d5016
    style Copy1 fill:#1a3a5d
    style Copy2 fill:#1a3a5d
    style Copy3 fill:#5d3a1a
```

---

## 5. Backup and Restore Flow

```mermaid
%%{init: {'theme':'dark'}}%%
flowchart TD
    Start([Backup Schedule]) --> Type{Backup Type?}
    
    Type -->|Full| Full[Full Backup<br/>All data]
    Type -->|Incremental| Incr[Incremental Backup<br/>Changes since last]
    Type -->|Differential| Diff[Differential Backup<br/>Changes since full]
    
    Full --> Compress[Compress Data]
    Incr --> Compress
    Diff --> Compress
    
    Compress --> Encrypt[Encrypt Backup]
    
    Encrypt --> Store{Storage Location?}
    
    Store -->|Local| Local[(Local Storage)]
    Store -->|Cloud| Cloud[(Cloud Storage)]
    Store -->|Tape| Tape[(Tape Archive)]
    
    Local --> Verify[Verify Backup]
    Cloud --> Verify
    Tape --> Verify
    
    Verify --> Success{Verification<br/>Successful?}
    
    Success -->|Yes| Log[✅ Log Success]
    Success -->|No| Alert[❌ Alert Admin]
    
    Log --> Done([Backup Complete])
    Alert --> Retry[Retry Backup]
    Retry --> Type
    
    style Full fill:#2d5016
    style Verify fill:#1a3a5d
    style Log fill:#2d5016
    style Alert fill:#5d1a3a
```

---

## 6. Recovery Time Objective (RTO) vs Recovery Point Objective (RPO)

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Timeline"
        T1[Last Backup<br/>00:00]
        T2[Failure Occurs<br/>14:30]
        T3[Failure Detected<br/>14:35]
        T4[Recovery Starts<br/>14:40]
        T5[System Restored<br/>15:00]
        
        T1 --> T2
        T2 --> T3
        T3 --> T4
        T4 --> T5
        
        RPO[RPO: Data Loss<br/>00:00 to 14:30<br/>14.5 hours]
        RTO[RTO: Downtime<br/>14:30 to 15:00<br/>30 minutes]
        
        T1 -.->|Data Loss| T2
        T2 -.->|Downtime| T5
    end
    
    style T2 fill:#5d1a3a
    style T5 fill:#2d5016
    style RPO fill:#5d3a1a
    style RTO fill:#1a3a5d
```

---

## 7. Continuous Backup with WAL Archiving

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Continuous Backup"
        DB[(Primary Database)]
        WAL_Gen[WAL Generation]
        WAL_Archive[WAL Archive<br/>Continuous]
        Base_Backup[Base Backup<br/>Weekly]
        
        DB --> WAL_Gen
        WAL_Gen -->|Every 16MB| WAL_Archive
        DB -.->|Weekly| Base_Backup
        
        Recovery[Recovery Process]
        Base_Backup -.->|Restore base| Recovery
        WAL_Archive -.->|Apply WAL| Recovery
        
        Timeline[Can restore to any point<br/>between backups]
    end
    
    style DB fill:#2d5016
    style WAL_Archive fill:#1a3a5d
    style Recovery fill:#5d3a1a
```

---

## 8. Backup Verification Process

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant Scheduler
    participant Backup as Backup System
    participant Storage as Backup Storage
    participant Test as Test Environment
    participant Monitor as Monitoring
    
    Scheduler->>Backup: Trigger backup
    Backup->>Storage: Write backup
    Storage-->>Backup: Backup complete
    
    Backup->>Storage: Calculate checksum
    Storage-->>Backup: Checksum: ABC123
    
    Backup->>Monitor: Log backup metadata
    
    Note over Scheduler,Monitor: Verification Phase
    
    Scheduler->>Test: Restore to test env
    Test->>Storage: Read backup
    Storage-->>Test: Backup data
    
    Test->>Test: Verify checksum
    Test->>Test: Start database
    Test->>Test: Run integrity checks
    
    alt Verification Success
        Test-->>Monitor: ✅ Backup verified
    else Verification Failed
        Test-->>Monitor: ❌ Backup corrupted
        Monitor->>Backup: Trigger re-backup
    end
```

---

## 9. Disaster Recovery Tiers

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "DR Tiers"
        Tier0[Tier 0<br/>No DR<br/>RTO: Days/Weeks<br/>RPO: Days]
        Tier1[Tier 1<br/>Backup/Restore<br/>RTO: 24-72 hours<br/>RPO: 24 hours]
        Tier2[Tier 2<br/>Warm Standby<br/>RTO: 4-24 hours<br/>RPO: 1-4 hours]
        Tier3[Tier 3<br/>Hot Standby<br/>RTO: 1-4 hours<br/>RPO: Minutes]
        Tier4[Tier 4<br/>Active-Active<br/>RTO: Seconds<br/>RPO: Near-zero]
        
        Tier0 --> Tier1
        Tier1 --> Tier2
        Tier2 --> Tier3
        Tier3 --> Tier4
    end
    
    Cost[Cost & Complexity<br/>Increases →]
    
    style Tier0 fill:#5d1a3a
    style Tier1 fill:#5d3a1a
    style Tier2 fill:#3a5d1a
    style Tier3 fill:#1a3a5d
    style Tier4 fill:#2d5016
```

---

## 10. Backup Automation Workflow

```mermaid
%%{init: {'theme':'dark'}}%%
flowchart TD
    Cron[Cron Schedule<br/>Daily 2 AM] --> Check{Day of Week?}
    
    Check -->|Sunday| Full[Full Backup]
    Check -->|Mon-Sat| Incr[Incremental Backup]
    
    Full --> Compress1[Compress & Encrypt]
    Incr --> Compress1
    
    Compress1 --> Upload{Upload To?}
    
    Upload -->|Primary| S3[AWS S3]
    Upload -->|Secondary| GCS[Google Cloud Storage]
    
    S3 --> Verify1[Verify Checksum]
    GCS --> Verify1
    
    Verify1 --> Retention{Apply Retention?}
    
    Retention -->|Daily| Keep7[Keep 7 days]
    Retention -->|Weekly| Keep4[Keep 4 weeks]
    Retention -->|Monthly| Keep12[Keep 12 months]
    
    Keep7 --> Cleanup[Delete Old Backups]
    Keep4 --> Cleanup
    Keep12 --> Cleanup
    
    Cleanup --> Notify[Send Notification]
    
    Notify --> Success{Backup<br/>Successful?}
    
    Success -->|Yes| Email[✅ Email Success]
    Success -->|No| Alert[❌ Alert On-Call]
    
    Email --> Done([Complete])
    Alert --> Done
    
    style Full fill:#2d5016
    style S3 fill:#1a3a5d
    style Email fill:#2d5016
    style Alert fill:#5d1a3a
```

---

## Summary

These diagrams illustrate:
1. **Backup types** comparison (full, incremental, differential)
2. **Point-in-time recovery** process using WAL
3. **Write-ahead logging** for durability
4. **3-2-1 backup rule** for redundancy
5. **Backup and restore** workflow
6. **RTO vs RPO** concepts
7. **Continuous backup** with WAL archiving
8. **Backup verification** process
9. **Disaster recovery tiers** and trade-offs
10. **Backup automation** workflow

Use these diagrams to understand backup strategies and recovery procedures.

---

**Related**: [Lesson Content](lesson.md) | [Code Examples](examples/)
