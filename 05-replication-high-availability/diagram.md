# Replication & High Availability - Diagrams

This file contains all visual diagrams for understanding replication and high availability.

---

## 1. Master-Slave Replication Architecture

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Master-Slave Replication"
        App[Application Layer]
        LB[Load Balancer]
        
        Master[(Primary/Master<br/>Read + Write)]
        Slave1[(Replica 1<br/>Read Only)]
        Slave2[(Replica 2<br/>Read Only)]
        Slave3[(Replica 3<br/>Read Only)]
        
        App -->|Writes| Master
        App -->|Reads| LB
        
        LB --> Slave1
        LB --> Slave2
        LB --> Slave3
        
        Master -.->|WAL Stream| Slave1
        Master -.->|WAL Stream| Slave2
        Master -.->|WAL Stream| Slave3
        
        Monitor[Monitoring<br/>Replication Lag]
        
        Slave1 -.-> Monitor
        Slave2 -.-> Monitor
        Slave3 -.-> Monitor
    end
    
    style Master fill:#2d5016
    style Slave1 fill:#1a3a5d
    style Slave2 fill:#1a3a5d
    style Slave3 fill:#1a3a5d
```

---

## 2. Synchronous vs Asynchronous Replication

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant App
    participant Primary
    participant Replica
    
    Note over App,Replica: Synchronous Replication
    
    App->>Primary: WRITE data
    activate Primary
    
    Primary->>Primary: Write to WAL
    Primary->>Replica: Replicate
    activate Replica
    
    Replica->>Replica: Apply changes
    Replica-->>Primary: ACK
    deactivate Replica
    
    Primary-->>App: Success
    deactivate Primary
    
    Note over App,Replica: Total time: ~50ms
    
    Note over App,Replica: Asynchronous Replication
    
    App->>Primary: WRITE data
    activate Primary
    
    Primary->>Primary: Write to WAL
    Primary-->>App: Success (immediate)
    deactivate Primary
    
    Note over App,Replica: Total time: ~5ms
    
    Primary->>Replica: Replicate (async)
    activate Replica
    Replica->>Replica: Apply changes
    Replica-->>Primary: ACK
    deactivate Replica
```

---

## 3. Failover Process

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant Monitor
    participant Primary
    participant Replica1
    participant Replica2
    participant DNS
    participant App
    
    Note over Primary: Primary is healthy
    
    Monitor->>Primary: Health check
    Primary-->>Monitor: OK
    
    Note over Primary: Primary fails!
    
    Monitor->>Primary: Health check
    Primary--xMonitor: Timeout
    
    Monitor->>Monitor: Detect failure
    
    Monitor->>Replica1: Check lag
    Replica1-->>Monitor: Lag: 0.5s
    
    Monitor->>Replica2: Check lag
    Replica2-->>Monitor: Lag: 2.0s
    
    Note over Monitor: Choose Replica1 (lowest lag)
    
    Monitor->>Replica1: PROMOTE to primary
    activate Replica1
    Replica1->>Replica1: Become writable
    Replica1-->>Monitor: Promoted
    deactivate Replica1
    
    Monitor->>DNS: Update DNS/VIP
    DNS-->>Monitor: Updated
    
    Monitor->>Replica2: Follow new primary
    Replica2->>Replica1: Connect
    
    App->>Replica1: Write request
    Replica1-->>App: Success
    
    Note over Replica1: New primary operational
```

---

## 4. Multi-Master Replication

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Multi-Master Topology"
        App1[Application<br/>Region US-East]
        App2[Application<br/>Region US-West]
        App3[Application<br/>Region EU]
        
        M1[(Master 1<br/>US-East<br/>Read + Write)]
        M2[(Master 2<br/>US-West<br/>Read + Write)]
        M3[(Master 3<br/>EU<br/>Read + Write)]
        
        App1 --> M1
        App2 --> M2
        App3 --> M3
        
        M1 <-.->|Bi-directional<br/>Replication| M2
        M2 <-.->|Bi-directional<br/>Replication| M3
        M3 <-.->|Bi-directional<br/>Replication| M1
        
        CR[Conflict<br/>Resolution<br/>Engine]
        
        M1 -.-> CR
        M2 -.-> CR
        M3 -.-> CR
    end
    
    style M1 fill:#2d5016
    style M2 fill:#2d5016
    style M3 fill:#2d5016
    style CR fill:#5d1a3a
```

---

## 5. Leaderless Replication (Quorum)

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Leaderless Replication N=5, W=3, R=3"
        Client[Client]
        Coordinator[Coordinator Node]
        
        N1[(Node 1)]
        N2[(Node 2)]
        N3[(Node 3)]
        N4[(Node 4)]
        N5[(Node 5)]
        
        Client -->|Write Request| Coordinator
        
        Coordinator -->|Parallel Write| N1
        Coordinator -->|Parallel Write| N2
        Coordinator -->|Parallel Write| N3
        Coordinator -.->|Optional| N4
        Coordinator -.->|Optional| N5
        
        N1 -.->|ACK 1| Coordinator
        N2 -.->|ACK 2| Coordinator
        N3 -.->|ACK 3| Coordinator
        
        Coordinator -->|Success<br/>W=3 reached| Client
        
        Note1[Quorum Rule:<br/>W + R > N<br/>3 + 3 > 5 ✓]
    end
    
    style Coordinator fill:#5d3a1a
    style N1 fill:#1a3a5d
    style N2 fill:#1a3a5d
    style N3 fill:#1a3a5d
    style N4 fill:#3a3a3a
    style N5 fill:#3a3a3a
```

---

## 6. Replication Lag Monitoring

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Replication Lag Monitoring"
        Primary[(Primary<br/>LSN: 1000)]
        
        R1[(Replica 1<br/>LSN: 999<br/>Lag: 1)]
        R2[(Replica 2<br/>LSN: 995<br/>Lag: 5)]
        R3[(Replica 3<br/>LSN: 980<br/>Lag: 20)]
        
        Primary -.-> R1
        Primary -.-> R2
        Primary -.-> R3
        
        Monitor[Monitoring System]
        
        R1 -->|Report Lag| Monitor
        R2 -->|Report Lag| Monitor
        R3 -->|Report Lag| Monitor
        
        Alert[Alert System]
        
        Monitor -->|Lag > 10| Alert
        
        Status1[✅ Healthy<br/>Lag < 5]
        Status2[⚠️ Warning<br/>Lag 5-10]
        Status3[❌ Critical<br/>Lag > 10]
        
        R1 -.-> Status1
        R2 -.-> Status2
        R3 -.-> Status3
    end
    
    style R1 fill:#2d5016
    style R2 fill:#5d3a1a
    style R3 fill:#5d1a3a
```

---

## 7. Consistency Models Comparison

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Consistency Models"
        SC[Strong Consistency<br/>All nodes same data<br/>Synchronous replication]
        EC[Eventual Consistency<br/>Nodes converge over time<br/>Asynchronous replication]
        CC[Causal Consistency<br/>Causally related ops ordered<br/>Independent ops can reorder]
        RYW[Read-Your-Writes<br/>User sees own writes<br/>May not see others]
        
        SC -->|Guarantees| G1[Linearizability<br/>Single system image]
        EC -->|Guarantees| G2[Eventually consistent<br/>High availability]
        CC -->|Guarantees| G3[Causal order preserved<br/>Better than eventual]
        RYW -->|Guarantees| G4[Session consistency<br/>User experience]
        
        SC -.->|Trade-off| T1[Lower availability<br/>Higher latency]
        EC -.->|Trade-off| T2[Stale reads possible<br/>Conflicts possible]
    end
    
    style SC fill:#2d5016
    style EC fill:#1a3a5d
    style CC fill:#5d3a1a
    style RYW fill:#3a5d1a
```

---

## 8. Geographic Replication

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Multi-Region Replication"
        subgraph "US-East Region"
            USE_Primary[(Primary)]
            USE_Replica[(Replica)]
        end
        
        subgraph "US-West Region"
            USW_Primary[(Primary)]
            USW_Replica[(Replica)]
        end
        
        subgraph "EU Region"
            EU_Primary[(Primary)]
            EU_Replica[(Replica)]
        end
        
        USE_Primary <-.->|Cross-region<br/>Async Replication| USW_Primary
        USW_Primary <-.->|Cross-region<br/>Async Replication| EU_Primary
        EU_Primary <-.->|Cross-region<br/>Async Replication| USE_Primary
        
        USE_Primary -.->|Local<br/>Sync Replication| USE_Replica
        USW_Primary -.->|Local<br/>Sync Replication| USW_Replica
        EU_Primary -.->|Local<br/>Sync Replication| EU_Replica
        
        DNS[Global DNS<br/>GeoDNS Routing]
        
        DNS -->|Route to nearest| USE_Primary
        DNS -->|Route to nearest| USW_Primary
        DNS -->|Route to nearest| EU_Primary
    end
    
    style USE_Primary fill:#2d5016
    style USW_Primary fill:#2d5016
    style EU_Primary fill:#2d5016
```

---

## 9. Read-Write Splitting

```mermaid
%%{init: {'theme':'dark'}}%%
flowchart TD
    App[Application] --> Router{Query Router}
    
    Router -->|Write Query| CheckWrite{Write<br/>Operation?}
    Router -->|Read Query| CheckRead{Read<br/>Operation?}
    
    CheckWrite -->|INSERT/UPDATE/DELETE| Primary[(Primary<br/>Database)]
    
    CheckRead -->|SELECT| Strategy{Read<br/>Strategy?}
    
    Strategy -->|Round Robin| RR[Distribute evenly<br/>across replicas]
    Strategy -->|Least Lag| LL[Choose replica<br/>with lowest lag]
    Strategy -->|Geographic| GEO[Choose nearest<br/>replica]
    
    RR --> Replica1[(Replica 1)]
    RR --> Replica2[(Replica 2)]
    
    LL --> Replica1
    
    GEO --> Replica2
    
    Primary -.->|Replicate| Replica1
    Primary -.->|Replicate| Replica2
    
    style Primary fill:#2d5016
    style Replica1 fill:#1a3a5d
    style Replica2 fill:#1a3a5d
```

---

## 10. Conflict Resolution Strategies

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Conflict Resolution"
        Conflict[Write Conflict Detected]
        
        Conflict --> LWW[Last Write Wins<br/>Use timestamp]
        Conflict --> VV[Version Vectors<br/>Track causality]
        Conflict --> App[Application Logic<br/>Custom resolution]
        Conflict --> Manual[Manual Resolution<br/>Present to user]
        
        LWW --> Result1[Simple but may lose data<br/>Good for: counters, metrics]
        VV --> Result2[Complex but accurate<br/>Good for: collaborative editing]
        App --> Result3[Business logic driven<br/>Good for: domain-specific]
        Manual --> Result4[User decides<br/>Good for: critical data]
    end
    
    style LWW fill:#5d3a1a
    style VV fill:#3a5d1a
    style App fill:#1a3a5d
    style Manual fill:#5d1a3a
```

---

## Summary

These diagrams illustrate:
1. **Master-slave architecture** with read load balancing
2. **Synchronous vs asynchronous** replication trade-offs
3. **Failover process** for high availability
4. **Multi-master replication** with conflict resolution
5. **Leaderless replication** with quorum consensus
6. **Replication lag monitoring** and alerting
7. **Consistency models** and their guarantees
8. **Geographic replication** for global distribution
9. **Read-write splitting** strategies
10. **Conflict resolution** approaches

Use these diagrams to understand replication patterns and high availability strategies.

---

**Related**: [Lesson Content](lesson.md) | [Code Examples](examples/)
