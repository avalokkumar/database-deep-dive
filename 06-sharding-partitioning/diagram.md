# Sharding & Partitioning - Diagrams

This file contains all visual diagrams for understanding sharding and partitioning.

---

## 1. Horizontal vs Vertical Partitioning

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Horizontal Partitioning (Split Rows)"
        H_Original[Original Table<br/>1M rows]
        
        H_P1[Partition 1<br/>Rows 1-250K<br/>2020 data]
        H_P2[Partition 2<br/>Rows 250K-500K<br/>2021 data]
        H_P3[Partition 3<br/>Rows 500K-750K<br/>2022 data]
        H_P4[Partition 4<br/>Rows 750K-1M<br/>2023 data]
        
        H_Original --> H_P1
        H_Original --> H_P2
        H_Original --> H_P3
        H_Original --> H_P4
    end
    
    subgraph "Vertical Partitioning (Split Columns)"
        V_Original[Original Table<br/>20 columns]
        
        V_P1[Hot Data<br/>id, name, email<br/>Frequently accessed]
        V_P2[Cold Data<br/>bio, preferences<br/>Rarely accessed]
        
        V_Original --> V_P1
        V_Original --> V_P2
    end
    
    style H_P1 fill:#2d5016
    style H_P2 fill:#1a3a5d
    style H_P3 fill:#5d3a1a
    style H_P4 fill:#3a5d1a
    style V_P1 fill:#2d5016
    style V_P2 fill:#5d3a1a
```

---

## 2. Sharded Database Architecture

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Sharded Architecture"
        App[Application]
        Router[Shard Router<br/>Query Coordinator]
        
        Shard1[(Shard 1<br/>Users 1-1M<br/>PostgreSQL)]
        Shard2[(Shard 2<br/>Users 1M-2M<br/>PostgreSQL)]
        Shard3[(Shard 3<br/>Users 2M-3M<br/>PostgreSQL)]
        Shard4[(Shard 4<br/>Users 3M-4M<br/>PostgreSQL)]
        
        App --> Router
        
        Router -->|user_id: 500K| Shard1
        Router -->|user_id: 1.5M| Shard2
        Router -->|user_id: 2.5M| Shard3
        Router -->|user_id: 3.5M| Shard4
        
        Config[Shard Config<br/>Mapping Rules]
        Router -.-> Config
    end
    
    style Shard1 fill:#2d5016
    style Shard2 fill:#1a3a5d
    style Shard3 fill:#5d3a1a
    style Shard4 fill:#3a5d1a
```

---

## 3. Sharding Key Selection Flowchart

```mermaid
%%{init: {'theme':'dark'}}%%
flowchart TD
    Start([Choose Sharding Key]) --> Q1{High<br/>Cardinality?}
    
    Q1 -->|No| Bad1[❌ Bad Choice<br/>Low cardinality causes<br/>uneven distribution]
    Q1 -->|Yes| Q2{Even<br/>Distribution?}
    
    Q2 -->|No| Bad2[❌ Bad Choice<br/>Creates hotspots]
    Q2 -->|Yes| Q3{Frequently<br/>in Queries?}
    
    Q3 -->|No| Bad3[⚠️ Suboptimal<br/>Cross-shard queries]
    Q3 -->|Yes| Q4{Immutable?}
    
    Q4 -->|No| Bad4[⚠️ Risky<br/>Resharding needed<br/>if key changes]
    Q4 -->|Yes| Q5{Aligns with<br/>Access Patterns?}
    
    Q5 -->|No| Bad5[⚠️ Suboptimal<br/>May need joins<br/>across shards]
    Q5 -->|Yes| Good[✅ Good Sharding Key<br/>Use this!]
    
    style Good fill:#2d5016
    style Bad1 fill:#5d1a3a
    style Bad2 fill:#5d1a3a
    style Bad3 fill:#5d3a1a
    style Bad4 fill:#5d3a1a
    style Bad5 fill:#5d3a1a
```

---

## 4. Consistent Hashing Ring

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Consistent Hashing Ring"
        Ring[Hash Ring<br/>0 to 2^32-1]
        
        S1[Server A<br/>hash: 100]
        S2[Server B<br/>hash: 200]
        S3[Server C<br/>hash: 300]
        
        K1[Key: user_123<br/>hash: 150]
        K2[Key: user_456<br/>hash: 250]
        K3[Key: user_789<br/>hash: 50]
        
        Ring -.-> S1
        Ring -.-> S2
        Ring -.-> S3
        
        K1 -.->|Clockwise| S2
        K2 -.->|Clockwise| S3
        K3 -.->|Clockwise| S1
        
        Note1[Adding Server D at 175:<br/>Only keys 150-175 move<br/>from B to D]
    end
    
    style S1 fill:#2d5016
    style S2 fill:#1a3a5d
    style S3 fill:#5d3a1a
    style K1 fill:#3a5d1a
    style K2 fill:#3a5d1a
    style K3 fill:#3a5d1a
```

---

## 5. Resharding Process

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant App as Application
    participant Old as Old Shard Config
    participant New as New Shard Config
    participant S1 as Shard 1
    participant S2 as Shard 2
    participant S3 as Shard 3 (New)
    
    Note over App,S3: Phase 1: Preparation
    
    App->>New: Create new shard mapping
    App->>S3: Provision new shard
    
    Note over App,S3: Phase 2: Dual Write
    
    App->>Old: Write to old shards
    App->>New: Write to new shards
    
    Note over App,S3: Phase 3: Data Migration
    
    S1->>S3: Copy data (background)
    S2->>S3: Copy data (background)
    
    Note over App,S3: Phase 4: Verification
    
    App->>S3: Verify data consistency
    
    Note over App,S3: Phase 5: Cutover
    
    App->>New: Switch reads to new config
    App->>Old: Stop dual writes
    
    Note over App,S3: Resharding Complete
```

---

## 6. Hotspot Detection

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Unbalanced Shards (Hotspot)"
        Monitor[Monitoring System]
        
        Shard1[(Shard 1<br/>10K QPS<br/>80% CPU<br/>⚠️ HOT)]
        Shard2[(Shard 2<br/>2K QPS<br/>20% CPU<br/>✅ Normal)]
        Shard3[(Shard 3<br/>1K QPS<br/>15% CPU<br/>✅ Normal)]
        
        Monitor --> Shard1
        Monitor --> Shard2
        Monitor --> Shard3
        
        Alert[🚨 Alert:<br/>Shard 1 overloaded]
        Monitor --> Alert
        
        Solution[Solutions:<br/>1. Split Shard 1<br/>2. Add replicas<br/>3. Change shard key]
        Alert --> Solution
    end
    
    style Shard1 fill:#5d1a3a
    style Shard2 fill:#2d5016
    style Shard3 fill:#2d5016
```

---

## 7. Range vs Hash Partitioning

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Range Partitioning"
        R_Data[Data: user_id 1-1000]
        
        R_P1[Partition 1<br/>user_id 1-250]
        R_P2[Partition 2<br/>user_id 251-500]
        R_P3[Partition 3<br/>user_id 501-750]
        R_P4[Partition 4<br/>user_id 751-1000]
        
        R_Data --> R_P1
        R_Data --> R_P2
        R_Data --> R_P3
        R_Data --> R_P4
        
        R_Note[✅ Good for range queries<br/>❌ Risk of hotspots]
    end
    
    subgraph "Hash Partitioning"
        H_Data[Data: user_id 1-1000]
        
        H_P1[Partition 1<br/>hash % 4 = 0]
        H_P2[Partition 2<br/>hash % 4 = 1]
        H_P3[Partition 3<br/>hash % 4 = 2]
        H_P4[Partition 4<br/>hash % 4 = 3]
        
        H_Data -->|hash user_id| H_P1
        H_Data -->|hash user_id| H_P2
        H_Data -->|hash user_id| H_P3
        H_Data -->|hash user_id| H_P4
        
        H_Note[✅ Even distribution<br/>❌ No range queries]
    end
    
    style R_P1 fill:#2d5016
    style H_P1 fill:#1a3a5d
```

---

## 8. Cross-Shard Query

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant App as Application
    participant Router as Shard Router
    participant S1 as Shard 1
    participant S2 as Shard 2
    participant S3 as Shard 3
    
    Note over App,S3: Query: SELECT * FROM users WHERE age > 25
    
    App->>Router: Execute query
    
    Router->>S1: SELECT * WHERE age > 25
    Router->>S2: SELECT * WHERE age > 25
    Router->>S3: SELECT * WHERE age > 25
    
    activate S1
    activate S2
    activate S3
    
    S1-->>Router: Results (100 rows)
    S2-->>Router: Results (150 rows)
    S3-->>Router: Results (120 rows)
    
    deactivate S1
    deactivate S2
    deactivate S3
    
    Router->>Router: Merge & Sort Results
    Router-->>App: Combined Results (370 rows)
    
    Note over App,S3: Cross-shard queries are expensive!
```

---

## 9. Partition Pruning

```mermaid
%%{init: {'theme':'dark'}}%%
flowchart TD
    Query[Query: SELECT *<br/>WHERE date = '2023-06-15'] --> Analyzer[Query Analyzer]
    
    Analyzer --> Check{Partition Key<br/>in WHERE?}
    
    Check -->|Yes| Prune[Partition Pruning]
    Check -->|No| Scan[Scan All Partitions]
    
    Prune --> Identify[Identify Target Partition:<br/>2023_Q2]
    
    Identify --> P1[❌ Skip 2023_Q1]
    Identify --> P2[✅ Scan 2023_Q2]
    Identify --> P3[❌ Skip 2023_Q3]
    Identify --> P4[❌ Skip 2023_Q4]
    
    P2 --> Result[Fast Query<br/>1 partition scanned]
    
    Scan --> All[Scan All Partitions<br/>Slow Query]
    
    style P2 fill:#2d5016
    style Result fill:#2d5016
    style P1 fill:#3a3a3a
    style P3 fill:#3a3a3a
    style P4 fill:#3a3a3a
    style All fill:#5d1a3a
```

---

## 10. Shard Rebalancing

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Before Rebalancing"
        B_S1[(Shard 1<br/>500GB<br/>80% full)]
        B_S2[(Shard 2<br/>200GB<br/>32% full)]
        B_S3[(Shard 3<br/>150GB<br/>24% full)]
    end
    
    subgraph "Rebalancing Process"
        Process[1. Identify imbalance<br/>2. Calculate target distribution<br/>3. Move data<br/>4. Update routing]
    end
    
    subgraph "After Rebalancing"
        A_S1[(Shard 1<br/>300GB<br/>48% full)]
        A_S2[(Shard 2<br/>275GB<br/>44% full)]
        A_S3[(Shard 3<br/>275GB<br/>44% full)]
    end
    
    B_S1 --> Process
    B_S2 --> Process
    B_S3 --> Process
    
    Process --> A_S1
    Process --> A_S2
    Process --> A_S3
    
    style B_S1 fill:#5d1a3a
    style A_S1 fill:#2d5016
    style A_S2 fill:#2d5016
    style A_S3 fill:#2d5016
```

---

## Summary

These diagrams illustrate:
1. **Horizontal vs vertical partitioning** strategies
2. **Sharded architecture** with query routing
3. **Sharding key selection** decision process
4. **Consistent hashing** for minimal data movement
5. **Resharding process** for adding capacity
6. **Hotspot detection** and mitigation
7. **Range vs hash partitioning** trade-offs
8. **Cross-shard queries** complexity
9. **Partition pruning** optimization
10. **Shard rebalancing** for even distribution

Use these diagrams to understand sharding and partitioning strategies.

---

**Related**: [Lesson Content](lesson.md) | [Code Examples](examples/)
