# Operations & Tooling - Diagrams

This file contains all visual diagrams for understanding database operations and tooling.

---

## 1. Schema Migration Workflow

```mermaid
%%{init: {'theme':'dark'}}%%
flowchart TD
    Start([New Schema Change]) --> Create[Create Migration Script<br/>V1__create_users.sql]
    
    Create --> Review[Code Review]
    
    Review --> Test[Test on Dev Environment]
    
    Test --> Success{Tests Pass?}
    
    Success -->|No| Fix[Fix Issues]
    Fix --> Create
    
    Success -->|Yes| Stage[Deploy to Staging]
    
    Stage --> Verify[Verify on Staging]
    
    Verify --> Prod{Ready for<br/>Production?}
    
    Prod -->|No| Rollback1[Rollback Staging]
    Rollback1 --> Fix
    
    Prod -->|Yes| Backup[Backup Production DB]
    
    Backup --> Deploy[Deploy to Production]
    
    Deploy --> Monitor[Monitor for Issues]
    
    Monitor --> Check{Issues<br/>Detected?}
    
    Check -->|Yes| Rollback2[Rollback Migration]
    Check -->|No| Complete[✅ Migration Complete]
    
    Rollback2 --> Investigate[Investigate Issues]
    Investigate --> Fix
    
    style Complete fill:#2d5016
    style Deploy fill:#1a3a5d
    style Rollback2 fill:#5d1a3a
```

---

## 2. Monitoring Stack Architecture

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Database Tier"
        DB1[(Primary DB)]
        DB2[(Replica 1)]
        DB3[(Replica 2)]
    end
    
    subgraph "Metrics Collection"
        Exporter1[PostgreSQL Exporter]
        Exporter2[Node Exporter]
        
        DB1 --> Exporter1
        DB1 --> Exporter2
    end
    
    subgraph "Monitoring Stack"
        Prometheus[Prometheus<br/>Time-Series DB]
        
        Exporter1 --> Prometheus
        Exporter2 --> Prometheus
        
        Grafana[Grafana<br/>Visualization]
        
        Prometheus --> Grafana
        
        AlertManager[Alert Manager]
        
        Prometheus --> AlertManager
    end
    
    subgraph "Notifications"
        Email[Email]
        Slack[Slack]
        PagerDuty[PagerDuty]
        
        AlertManager --> Email
        AlertManager --> Slack
        AlertManager --> PagerDuty
    end
    
    style Prometheus fill:#2d5016
    style Grafana fill:#1a3a5d
    style AlertManager fill:#5d1a3a
```

---

## 3. Zero-Downtime Deployment

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant LB as Load Balancer
    participant App1 as App v1.0
    participant App2 as App v2.0 (New)
    participant DB as Database
    
    Note over LB,DB: Current State: v1.0 running
    
    LB->>App1: Route 100% traffic
    App1->>DB: Old schema queries
    
    Note over LB,DB: Step 1: Deploy backward-compatible schema
    
    App1->>DB: Add new column (nullable)
    
    Note over LB,DB: Step 2: Deploy new app version
    
    App2->>App2: Start new version
    LB->>App2: Route 10% traffic (canary)
    
    App2->>DB: Use new column
    App1->>DB: Ignore new column
    
    Note over LB,DB: Step 3: Gradually shift traffic
    
    LB->>App1: Route 50% traffic
    LB->>App2: Route 50% traffic
    
    Note over LB,DB: Step 4: Complete migration
    
    LB->>App2: Route 100% traffic
    App1->>App1: Shutdown old version
    
    Note over LB,DB: Step 5: Cleanup old schema
    
    App2->>DB: Remove old column
```

---

## 4. Blue-Green Deployment

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Blue Environment (Current)"
        Blue_LB[Load Balancer]
        Blue_App1[App Instance 1]
        Blue_App2[App Instance 2]
        Blue_DB[(Database)]
        
        Blue_LB --> Blue_App1
        Blue_LB --> Blue_App2
        Blue_App1 --> Blue_DB
        Blue_App2 --> Blue_DB
    end
    
    subgraph "Green Environment (New)"
        Green_LB[Load Balancer]
        Green_App1[App Instance 1 v2]
        Green_App2[App Instance 2 v2]
        Green_DB[(Database)]
        
        Green_LB --> Green_App1
        Green_LB --> Green_App2
        Green_App1 --> Green_DB
        Green_App2 --> Green_DB
    end
    
    DNS[DNS/Router]
    
    DNS -->|Current| Blue_LB
    DNS -.->|Switch| Green_LB
    
    Rollback[Quick Rollback] -.->|Switch Back| Blue_LB
    
    style Blue_LB fill:#1a3a5d
    style Green_LB fill:#2d5016
    style Rollback fill:#5d1a3a
```

---

## 5. Database Scaling Strategies

```mermaid
%%{init: {'theme':'dark'}}%%
flowchart TD
    Start([Performance Issues]) --> Analyze{Bottleneck?}
    
    Analyze -->|CPU/Memory| Vertical[Vertical Scaling<br/>Upgrade hardware]
    Analyze -->|Read Load| Replicas[Horizontal Scaling<br/>Add read replicas]
    Analyze -->|Write Load| Sharding[Sharding<br/>Distribute writes]
    Analyze -->|Storage| Storage[Storage Scaling<br/>Add disk space]
    
    Vertical --> Monitor1[Monitor Performance]
    Replicas --> Monitor1
    Sharding --> Monitor1
    Storage --> Monitor1
    
    Monitor1 --> Improved{Performance<br/>Improved?}
    
    Improved -->|Yes| Success[✅ Scaling Complete]
    Improved -->|No| Advanced[Advanced Optimization]
    
    Advanced --> Options{Next Step?}
    
    Options --> Cache[Add Caching Layer]
    Options --> Optimize[Query Optimization]
    Options --> Partition[Table Partitioning]
    
    Cache --> Monitor1
    Optimize --> Monitor1
    Partition --> Monitor1
    
    style Success fill:#2d5016
    style Sharding fill:#1a3a5d
    style Cache fill:#5d3a1a
```

---

## 6. Continuous Integration/Deployment Pipeline

```mermaid
%%{init: {'theme':'dark'}}%%
graph LR
    subgraph "CI/CD Pipeline"
        Commit[Code Commit] --> Build[Build]
        Build --> Test[Run Tests]
        Test --> Migrate[Test Migrations]
        Migrate --> Staging[Deploy to Staging]
        Staging --> Smoke[Smoke Tests]
        Smoke --> Approve[Manual Approval]
        Approve --> Prod[Deploy to Production]
        Prod --> Monitor[Monitor]
        
        Monitor --> Alert{Issues?}
        Alert -->|Yes| Rollback[Auto Rollback]
        Alert -->|No| Success[✅ Deployed]
    end
    
    style Build fill:#1a3a5d
    style Prod fill:#2d5016
    style Rollback fill:#5d1a3a
```

---

## 7. Capacity Planning Process

```mermaid
%%{init: {'theme':'dark'}}%%
flowchart TD
    Start([Capacity Planning]) --> Collect[Collect Current Metrics<br/>CPU, Memory, Disk, IOPS]
    
    Collect --> Analyze[Analyze Growth Trends]
    
    Analyze --> Forecast[Forecast Future Needs<br/>6-12 months]
    
    Forecast --> Current{Current Capacity<br/>Sufficient?}
    
    Current -->|Yes| Schedule[Schedule Next Review]
    Current -->|No| Plan[Plan Scaling]
    
    Plan --> Options{Scaling Option?}
    
    Options --> Vertical[Vertical Scaling]
    Options --> Horizontal[Horizontal Scaling]
    Options --> Optimize[Optimization]
    
    Vertical --> Cost1[Calculate Cost]
    Horizontal --> Cost1
    Optimize --> Cost1
    
    Cost1 --> Budget{Within Budget?}
    
    Budget -->|No| Negotiate[Negotiate/Optimize]
    Negotiate --> Options
    
    Budget -->|Yes| Implement[Implement Changes]
    
    Implement --> Verify[Verify Capacity]
    
    Verify --> Document[Document Changes]
    
    Document --> Schedule
    
    style Implement fill:#2d5016
    style Budget fill:#5d3a1a
```

---

## 8. Incident Response Workflow

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant Monitor as Monitoring
    participant Alert as Alert System
    participant OnCall as On-Call Engineer
    participant Team as Team
    participant DB as Database
    
    Monitor->>Alert: Threshold exceeded
    Alert->>OnCall: Page on-call engineer
    
    OnCall->>OnCall: Acknowledge alert
    OnCall->>DB: Investigate issue
    
    alt Critical Issue
        OnCall->>Team: Escalate to team
        Team->>DB: Emergency response
        Team->>Team: Implement fix
    else Non-Critical
        OnCall->>DB: Implement fix
    end
    
    OnCall->>Monitor: Verify resolution
    Monitor-->>OnCall: Metrics normal
    
    OnCall->>Alert: Close incident
    OnCall->>Team: Post-mortem
    
    Team->>Team: Document lessons learned
    Team->>Team: Update runbooks
```

---

## 9. Database Health Dashboard

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Health Metrics"
        M1[Query Performance<br/>p50, p95, p99 latency]
        M2[Connection Pool<br/>Active/Idle connections]
        M3[Replication Lag<br/>Primary-Replica delay]
        M4[Cache Hit Ratio<br/>Buffer pool efficiency]
        M5[Disk Usage<br/>Storage capacity]
        M6[Error Rate<br/>Failed queries]
        
        M1 --> Status1{Status}
        M2 --> Status2{Status}
        M3 --> Status3{Status}
        M4 --> Status4{Status}
        M5 --> Status5{Status}
        M6 --> Status6{Status}
        
        Status1 -->|Good| Green1[✅]
        Status1 -->|Warning| Yellow1[⚠️]
        Status1 -->|Critical| Red1[❌]
        
        Status3 -->|< 1s| Green3[✅]
        Status3 -->|1-5s| Yellow3[⚠️]
        Status3 -->|> 5s| Red3[❌]
    end
    
    style Green1 fill:#2d5016
    style Yellow1 fill:#5d3a1a
    style Red1 fill:#5d1a3a
```

---

## 10. Disaster Recovery Drill Process

```mermaid
%%{init: {'theme':'dark'}}%%
flowchart TD
    Start([Schedule DR Drill]) --> Plan[Create Drill Plan<br/>Define scenarios]
    
    Plan --> Notify[Notify Team<br/>Schedule drill time]
    
    Notify --> Backup[Verify Backups Available]
    
    Backup --> Simulate[Simulate Failure<br/>Take primary offline]
    
    Simulate --> Timer[⏱️ Start Timer]
    
    Timer --> Detect[Detection Time]
    
    Detect --> Respond[Team Response]
    
    Respond --> Failover[Execute Failover]
    
    Failover --> Verify[Verify System Operational]
    
    Verify --> StopTimer[⏱️ Stop Timer]
    
    StopTimer --> Measure[Measure RTO/RPO]
    
    Measure --> Compare{Met SLA?}
    
    Compare -->|Yes| Success[✅ Drill Successful]
    Compare -->|No| Issues[❌ Identify Issues]
    
    Issues --> Improve[Create Improvement Plan]
    
    Success --> Document[Document Results]
    Improve --> Document
    
    Document --> Review[Team Review]
    
    Review --> Action[Action Items]
    
    Action --> Schedule[Schedule Next Drill]
    
    style Success fill:#2d5016
    style Issues fill:#5d1a3a
    style Failover fill:#1a3a5d
```

---

## Summary

These diagrams illustrate:
1. **Schema migration** workflow with rollback
2. **Monitoring stack** architecture (Prometheus/Grafana)
3. **Zero-downtime deployment** strategy
4. **Blue-green deployment** pattern
5. **Database scaling** decision tree
6. **CI/CD pipeline** for database changes
7. **Capacity planning** process
8. **Incident response** workflow
9. **Health dashboard** metrics
10. **Disaster recovery drill** process

Use these diagrams to understand database operations and tooling strategies.

---

**Related**: [Lesson Content](lesson.md) | [Code Examples](examples/)
