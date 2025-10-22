# Caching & Performance Optimization - Diagrams

This file contains all visual diagrams for understanding caching strategies.

---

## 1. Cache-Aside Pattern

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant App as Application
    participant Cache as Cache (Redis)
    participant DB as Database
    
    Note over App,DB: Read Operation
    
    App->>Cache: GET user:123
    
    alt Cache Hit
        Cache-->>App: Return cached data
        Note over App: Fast response (1-5ms)
    else Cache Miss
        Cache-->>App: NULL
        App->>DB: SELECT * FROM users WHERE id=123
        DB-->>App: Return data
        App->>Cache: SET user:123, data, TTL=300
        Note over App: Slower response (50-100ms)
    end
    
    Note over App,DB: Write Operation
    
    App->>DB: UPDATE users SET name='Alice' WHERE id=123
    DB-->>App: Success
    App->>Cache: DELETE user:123
    Note over Cache: Invalidate stale data
```

---

## 2. Write Strategies Comparison

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Write-Through"
        WT_App[Application]
        WT_Cache[Cache]
        WT_DB[Database]
        
        WT_App -->|1. Write| WT_Cache
        WT_Cache -->|2. Write| WT_DB
        WT_DB -->|3. Confirm| WT_Cache
        WT_Cache -->|4. Confirm| WT_App
        
        WT_Note[✅ Consistency guaranteed<br/>❌ Higher write latency]
    end
    
    subgraph "Write-Behind"
        WB_App[Application]
        WB_Cache[Cache]
        WB_Queue[Write Queue]
        WB_DB[Database]
        
        WB_App -->|1. Write| WB_Cache
        WB_Cache -->|2. Immediate confirm| WB_App
        WB_Cache -.->|3. Async| WB_Queue
        WB_Queue -.->|4. Batch write| WB_DB
        
        WB_Note[✅ Lower write latency<br/>❌ Risk of data loss]
    end
    
    subgraph "Write-Around"
        WA_App[Application]
        WA_Cache[Cache]
        WA_DB[Database]
        
        WA_App -->|1. Write| WA_DB
        WA_DB -->|2. Confirm| WA_App
        WA_App -->|3. Invalidate| WA_Cache
        
        WA_Note[✅ Good for write-heavy<br/>❌ Cache miss on next read]
    end
    
    style WT_Cache fill:#2d5016
    style WB_Cache fill:#1a3a5d
    style WA_DB fill:#5d3a1a
```

---

## 3. Multi-Level Caching

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    Request[Client Request] --> L1{L1 Cache<br/>Local Memory<br/>100μs}
    
    L1 -->|Hit| Return1[Return Data<br/>Ultra Fast]
    L1 -->|Miss| L2{L2 Cache<br/>Redis<br/>1-5ms}
    
    L2 -->|Hit| Store1[Store in L1]
    Store1 --> Return2[Return Data<br/>Fast]
    
    L2 -->|Miss| DB[(Database<br/>50-100ms)]
    
    DB --> Store2[Store in L2]
    Store2 --> Store3[Store in L1]
    Store3 --> Return3[Return Data<br/>Slow]
    
    style L1 fill:#2d5016
    style L2 fill:#1a3a5d
    style DB fill:#5d3a1a
```

---

## 4. Cache Stampede Problem

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant R1 as Request 1
    participant R2 as Request 2
    participant R3 as Request 3
    participant Cache as Cache
    participant DB as Database
    
    Note over R1,DB: Cache expires at T=0
    
    R1->>Cache: GET key (T=0.1s)
    Cache-->>R1: MISS
    
    R2->>Cache: GET key (T=0.2s)
    Cache-->>R2: MISS
    
    R3->>Cache: GET key (T=0.3s)
    Cache-->>R3: MISS
    
    Note over R1,DB: All requests hit database!
    
    R1->>DB: Query
    R2->>DB: Query
    R3->>DB: Query
    
    DB-->>R1: Data
    DB-->>R2: Data
    DB-->>R3: Data
    
    R1->>Cache: SET key
    R2->>Cache: SET key
    R3->>Cache: SET key
    
    Note over R1,DB: Database overloaded!
```

---

## 5. Cache Stampede Prevention

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant R1 as Request 1
    participant R2 as Request 2
    participant R3 as Request 3
    participant Lock as Distributed Lock
    participant Cache as Cache
    participant DB as Database
    
    R1->>Cache: GET key
    Cache-->>R1: MISS
    
    R1->>Lock: ACQUIRE lock:key
    Lock-->>R1: SUCCESS
    
    R2->>Cache: GET key
    Cache-->>R2: MISS
    R2->>Lock: ACQUIRE lock:key
    Lock-->>R2: WAIT...
    
    R3->>Cache: GET key
    Cache-->>R3: MISS
    R3->>Lock: ACQUIRE lock:key
    Lock-->>R3: WAIT...
    
    R1->>DB: Query (only one!)
    DB-->>R1: Data
    R1->>Cache: SET key
    R1->>Lock: RELEASE lock:key
    
    R2->>Cache: GET key
    Cache-->>R2: HIT (cached by R1)
    
    R3->>Cache: GET key
    Cache-->>R3: HIT (cached by R1)
    
    Note over R1,DB: Only 1 database query!
```

---

## 6. Cache Invalidation Strategies

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "TTL-Based"
        TTL_Write[Write Data]
        TTL_Cache[Cache with TTL=300s]
        
        TTL_Write --> TTL_Cache
        TTL_Cache -.->|Auto-expire after 5min| TTL_Expire[Expired]
        
        TTL_Note[✅ Simple<br/>❌ May serve stale data]
    end
    
    subgraph "Event-Based"
        Event_Write[Write Data]
        Event_DB[Database]
        Event_Pub[Pub/Sub]
        Event_Cache1[Cache Instance 1]
        Event_Cache2[Cache Instance 2]
        Event_Cache3[Cache Instance 3]
        
        Event_Write --> Event_DB
        Event_DB --> Event_Pub
        Event_Pub -->|Invalidate| Event_Cache1
        Event_Pub -->|Invalidate| Event_Cache2
        Event_Pub -->|Invalidate| Event_Cache3
        
        Event_Note[✅ Immediate consistency<br/>❌ More complex]
    end
    
    subgraph "Version-Based"
        Ver_Data[Data v1]
        Ver_Update[Update to v2]
        Ver_Cache1[Cache: key:v1]
        Ver_Cache2[Cache: key:v2]
        
        Ver_Data --> Ver_Cache1
        Ver_Update --> Ver_Cache2
        Ver_Cache1 -.->|Old version ignored| Ver_Ignore[Ignored]
        
        Ver_Note[✅ No invalidation needed<br/>❌ More storage]
    end
    
    style TTL_Cache fill:#2d5016
    style Event_Pub fill:#1a3a5d
    style Ver_Cache2 fill:#5d3a1a
```

---

## 7. Cache Hit Ratio Optimization

```mermaid
%%{init: {'theme':'dark'}}%%
flowchart TD
    Start([Monitor Cache]) --> Measure{Hit Ratio?}
    
    Measure -->|> 95%| Excellent[✅ Excellent<br/>Keep current strategy]
    Measure -->|90-95%| Good[✅ Good<br/>Minor optimizations]
    Measure -->|80-90%| Fair[⚠️ Fair<br/>Review cache keys]
    Measure -->|< 80%| Poor[❌ Poor<br/>Major changes needed]
    
    Fair --> Actions1[Actions:<br/>- Increase cache size<br/>- Adjust TTL<br/>- Cache more data]
    
    Poor --> Actions2[Actions:<br/>- Review access patterns<br/>- Implement warming<br/>- Add cache layers<br/>- Check eviction policy]
    
    Actions1 --> Retest[Re-measure]
    Actions2 --> Retest
    
    Retest --> Measure
    
    style Excellent fill:#2d5016
    style Good fill:#2d5016
    style Fair fill:#5d3a1a
    style Poor fill:#5d1a3a
```

---

## 8. Cache Warming Strategy

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant Scheduler
    participant Warmer as Cache Warmer
    participant DB as Database
    participant Cache as Cache
    participant App as Application
    
    Note over Scheduler,App: Scheduled Cache Warming
    
    Scheduler->>Warmer: Trigger warming (e.g., 3 AM)
    activate Warmer
    
    Warmer->>DB: Query hot data
    DB-->>Warmer: Return data
    
    Warmer->>Cache: Pre-populate cache
    Cache-->>Warmer: Success
    
    deactivate Warmer
    
    Note over Scheduler,App: Application Starts
    
    App->>Cache: GET user:popular
    Cache-->>App: HIT (already warmed)
    
    Note over App: Fast response on first request!
```

---

## 9. Distributed Cache Architecture

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Application Tier"
        App1[App Instance 1]
        App2[App Instance 2]
        App3[App Instance 3]
    end
    
    subgraph "Cache Tier (Redis Cluster)"
        Master1[(Redis Master 1<br/>Slots 0-5460)]
        Master2[(Redis Master 2<br/>Slots 5461-10922)]
        Master3[(Redis Master 3<br/>Slots 10923-16383)]
        
        Slave1[(Redis Slave 1)]
        Slave2[(Redis Slave 2)]
        Slave3[(Redis Slave 3)]
        
        Master1 -.->|Replicate| Slave1
        Master2 -.->|Replicate| Slave2
        Master3 -.->|Replicate| Slave3
    end
    
    App1 --> Master1
    App1 --> Master2
    App1 --> Master3
    
    App2 --> Master1
    App2 --> Master2
    App2 --> Master3
    
    App3 --> Master1
    App3 --> Master2
    App3 --> Master3
    
    style Master1 fill:#2d5016
    style Master2 fill:#2d5016
    style Master3 fill:#2d5016
    style Slave1 fill:#1a3a5d
    style Slave2 fill:#1a3a5d
    style Slave3 fill:#1a3a5d
```

---

## 10. Cache Performance Metrics

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Key Metrics"
        M1[Hit Ratio<br/>Cache Hits / Total Requests<br/>Target: > 90%]
        M2[Latency<br/>Response Time<br/>Target: < 5ms]
        M3[Memory Usage<br/>Used / Total Memory<br/>Target: 70-80%]
        M4[Eviction Rate<br/>Evictions / Second<br/>Target: Low]
        M5[Connection Count<br/>Active Connections<br/>Monitor for leaks]
    end
    
    subgraph "Actions"
        A1[Low Hit Ratio → Review cache strategy]
        A2[High Latency → Check network/load]
        A3[High Memory → Increase capacity or reduce TTL]
        A4[High Evictions → Increase cache size]
        A5[High Connections → Check connection pooling]
    end
    
    M1 -.-> A1
    M2 -.-> A2
    M3 -.-> A3
    M4 -.-> A4
    M5 -.-> A5
    
    style M1 fill:#2d5016
    style M2 fill:#2d5016
    style M3 fill:#5d3a1a
    style M4 fill:#5d3a1a
    style M5 fill:#1a3a5d
```

---

## Summary

These diagrams illustrate:

1. **Cache-aside pattern** for read-through caching
2. **Write strategies** comparison (through, behind, around)
3. **Multi-level caching** for optimal performance
4. **Cache stampede** problem and its impact
5. **Stampede prevention** using distributed locks
6. **Invalidation strategies** (TTL, event-based, version-based)
7. **Hit ratio optimization** decision tree
8. **Cache warming** for cold start prevention
9. **Distributed cache** architecture
10. **Performance metrics** and monitoring

Use these diagrams to understand caching patterns and optimization strategies.

---

**Related**: [Lesson Content](lesson.md) | [Code Examples](examples/)
