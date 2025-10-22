# Indexing & Query Optimization - Diagrams

This file contains all visual diagrams for understanding indexes and query optimization.

---

## 1. B-Tree Index Structure

Detailed structure of a B-tree index showing how data is organized.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "B-Tree Index on users(age)"
        Root["Root Node<br/>[25, 50, 75]"]
        
        L1_1["Internal Node<br/>[10, 15, 20]"]
        L1_2["Internal Node<br/>[30, 35, 40]"]
        L1_3["Internal Node<br/>[55, 60, 65]"]
        L1_4["Internal Node<br/>[80, 85, 90]"]
        
        Leaf1["Leaf: 5-9<br/>→ Row IDs"]
        Leaf2["Leaf: 10-14<br/>→ Row IDs"]
        Leaf3["Leaf: 15-19<br/>→ Row IDs"]
        Leaf4["Leaf: 20-24<br/>→ Row IDs"]
        
        Leaf5["Leaf: 25-29<br/>→ Row IDs"]
        Leaf6["Leaf: 30-34<br/>→ Row IDs"]
        Leaf7["Leaf: 35-39<br/>→ Row IDs"]
        Leaf8["Leaf: 40-49<br/>→ Row IDs"]
        
        Root -->|< 25| L1_1
        Root -->|25-50| L1_2
        Root -->|50-75| L1_3
        Root -->|> 75| L1_4
        
        L1_1 --> Leaf1
        L1_1 --> Leaf2
        L1_1 --> Leaf3
        L1_1 --> Leaf4
        
        L1_2 --> Leaf5
        L1_2 --> Leaf6
        L1_2 --> Leaf7
        L1_2 --> Leaf8
        
        Leaf1 -.->|Next| Leaf2
        Leaf2 -.->|Next| Leaf3
        Leaf3 -.->|Next| Leaf4
        Leaf4 -.->|Next| Leaf5
    end
    
    style Root fill:#2d5016
    style L1_1 fill:#1a3a5d
    style L1_2 fill:#1a3a5d
    style L1_3 fill:#1a3a5d
    style L1_4 fill:#1a3a5d
    style Leaf1 fill:#5d3a1a
    style Leaf2 fill:#5d3a1a
    style Leaf3 fill:#5d3a1a
    style Leaf4 fill:#5d3a1a
```

**Key Features**:

- Balanced tree (all leaves at same depth)
- Sorted keys enable range queries
- Leaf nodes linked for sequential access
- Typical height: 3-4 levels for millions of rows

---

## 2. Index Scan vs Table Scan

Comparison of query execution with and without indexes.

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant Q as Query
    participant I as Index
    participant T as Table
    
    Note over Q,T: Scenario 1: With Index (Fast)
    
    Q->>I: WHERE age = 30
    activate I
    I->>I: Navigate B-tree (3 reads)
    I->>I: Find matching keys
    I-->>Q: Row IDs: [101, 205, 389]
    deactivate I
    
    Q->>T: Fetch rows by ID
    activate T
    T-->>Q: Return 3 rows
    deactivate T
    
    Note over Q,T: Total I/O: ~6 operations
    
    Note over Q,T: Scenario 2: Without Index (Slow)
    
    Q->>T: WHERE age = 30
    activate T
    T->>T: Scan page 1 (100 rows)
    T->>T: Scan page 2 (100 rows)
    T->>T: Scan page 3 (100 rows)
    T->>T: ... scan all pages ...
    T->>T: Scan page N (100 rows)
    T-->>Q: Return matching rows
    deactivate T
    
    Note over Q,T: Total I/O: N pages (full scan)
```

---

## 3. Covering Index Optimization

Shows how covering indexes eliminate table lookups.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Non-Covering Index"
        Q1[Query: SELECT email, name<br/>WHERE email = 'alice@example.com']
        
        I1[Index: email]
        T1[Table: users]
        
        Q1 -->|1. Search| I1
        I1 -->|2. Get Row ID| I1
        I1 -->|3. Lookup| T1
        T1 -->|4. Return email, name| Q1
        
        Note1[4 I/O operations]
    end
    
    subgraph "Covering Index"
        Q2[Query: SELECT email, name<br/>WHERE email = 'alice@example.com']
        
        I2[Index: email, name]
        
        Q2 -->|1. Search| I2
        I2 -->|2. Return email, name| Q2
        
        Note2[2 I/O operations<br/>50% faster!]
    end
    
    style I1 fill:#5d3a1a
    style T1 fill:#5d1a3a
    style I2 fill:#2d5016
    style Note2 fill:#2d5016
```

---

## 4. Composite Index Column Order

Demonstrates the importance of column order in composite indexes.

```mermaid
%%{init: {'theme':'dark'}}%%
flowchart TD
    Start[Query: WHERE city = 'NYC'<br/>AND age = 30] --> Index{Which Index?}
    
    Index -->|Option 1| Idx1[Index: city, age]
    Index -->|Option 2| Idx2[Index: age, city]
    
    Idx1 --> Step1_1[1. Find 'NYC' in index<br/>Fast: Direct lookup]
    Step1_1 --> Step1_2[2. Within NYC, find age=30<br/>Fast: Already filtered]
    Step1_2 --> Result1[✅ Efficient<br/>Uses full index]
    
    Idx2 --> Step2_1[1. Find age=30 in index<br/>Moderate: Many matches]
    Step2_1 --> Step2_2[2. Filter by city='NYC'<br/>Slow: Sequential scan]
    Step2_2 --> Result2[⚠️ Less Efficient<br/>Partial index usage]
    
    style Idx1 fill:#2d5016
    style Result1 fill:#2d5016
    style Idx2 fill:#5d3a1a
    style Result2 fill:#5d3a1a
```

**Rule**: Put equality conditions before range conditions, high selectivity before low selectivity.

---

## 5. Query Execution Plan Flow

Flowchart showing how the query optimizer chooses an execution plan.

```mermaid
%%{init: {'theme':'dark'}}%%
flowchart TD
    Query[SQL Query] --> Parse[Parse & Validate]
    Parse --> Rewrite[Query Rewrite]
    
    Rewrite --> Plans[Generate Candidate Plans]
    
    Plans --> Plan1[Plan 1: Seq Scan<br/>Cost: 1000]
    Plans --> Plan2[Plan 2: Index Scan<br/>Cost: 50]
    Plans --> Plan3[Plan 3: Bitmap Scan<br/>Cost: 100]
    
    Plan1 --> Cost[Cost Estimation]
    Plan2 --> Cost
    Plan3 --> Cost
    
    Cost --> Choose{Choose<br/>Lowest Cost}
    
    Choose --> Selected[Plan 2: Index Scan<br/>Cost: 50]
    
    Selected --> Execute[Execute Plan]
    Execute --> Result[Return Results]
    
    style Plan2 fill:#2d5016
    style Selected fill:#2d5016
    style Result fill:#2d5016
```

---

## 6. Index Types Comparison

Visual comparison of different index types and their use cases.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "B-Tree Index"
        BT[Sorted Tree Structure]
        BT_Use1[✅ Equality: id = 100]
        BT_Use2[✅ Range: age BETWEEN 25 AND 35]
        BT_Use3[✅ Sorting: ORDER BY name]
        BT_Use4[✅ Prefix: name LIKE 'Alice%']
        
        BT --> BT_Use1
        BT --> BT_Use2
        BT --> BT_Use3
        BT --> BT_Use4
    end
    
    subgraph "Hash Index"
        HI[Hash Table]
        HI_Use1[✅ Equality: email = 'alice@example.com']
        HI_No1[❌ Range queries]
        HI_No2[❌ Sorting]
        HI_No3[❌ Prefix matching]
        
        HI --> HI_Use1
        HI -.-> HI_No1
        HI -.-> HI_No2
        HI -.-> HI_No3
    end
    
    subgraph "GiST Index"
        GI[Generalized Search Tree]
        GI_Use1[✅ Geometric: point <-> point]
        GI_Use2[✅ Range types: daterange]
        GI_Use3[✅ Full-text search]
        
        GI --> GI_Use1
        GI --> GI_Use2
        GI --> GI_Use3
    end
    
    subgraph "GIN Index"
        GIN[Inverted Index]
        GIN_Use1[✅ Arrays: tags @> ARRAY]
        GIN_Use2[✅ JSONB: metadata @> JSON]
        GIN_Use3[✅ Full-text: tsvector @@]
        
        GIN --> GIN_Use1
        GIN --> GIN_Use2
        GIN --> GIN_Use3
    end
    
    style BT fill:#2d5016
    style HI fill:#1a3a5d
    style GI fill:#5d3a1a
    style GIN fill:#3a5d1a
```

---

## 7. Index Selection Decision Tree

Helps choose the right index type for your use case.

```mermaid
%%{init: {'theme':'dark'}}%%
flowchart TD
    Start([Choose Index Type]) --> DataType{Data Type?}
    
    DataType -->|Scalar| Scalar{Query Pattern?}
    DataType -->|Geometric| Geo[GiST Index<br/>Spatial queries]
    DataType -->|Array/JSONB| Array[GIN Index<br/>Containment queries]
    DataType -->|Full-Text| FT[GIN Index<br/>Text search]
    
    Scalar -->|Equality Only| Hash{Memory<br/>Available?}
    Scalar -->|Range/Sort| BTree[B-Tree Index<br/>Default choice]
    Scalar -->|Mixed| BTree
    
    Hash -->|Yes| HashIdx[Hash Index<br/>Fastest equality]
    Hash -->|No| BTree
    
    BTree --> Composite{Multiple<br/>Columns?}
    
    Composite -->|Yes| Order[Composite Index<br/>Order by selectivity]
    Composite -->|No| Single[Single Column Index]
    
    Order --> Covering{Frequently<br/>Queried Columns?}
    Single --> Covering
    
    Covering -->|Yes| CoverIdx[Covering Index<br/>Include extra columns]
    Covering -->|No| Regular[Regular Index]
    
    style BTree fill:#2d5016
    style CoverIdx fill:#2d5016
    style Geo fill:#1a3a5d
    style Array fill:#5d3a1a
    style FT fill:#3a5d1a
```

---

## 8. Query Optimization Process

Step-by-step process for optimizing slow queries.

```mermaid
%%{init: {'theme':'dark'}}%%
flowchart TD
    Slow[Slow Query Detected] --> Explain[Run EXPLAIN ANALYZE]
    
    Explain --> Scan{Scan Type?}
    
    Scan -->|Seq Scan| Missing[Missing Index?]
    Scan -->|Index Scan| Stats[Statistics Current?]
    Scan -->|Bitmap Scan| Multiple[Multiple Conditions]
    
    Missing -->|Yes| Create[Create Index]
    Missing -->|No| Selective{Selective<br/>Enough?}
    
    Selective -->|No| Rewrite[Rewrite Query]
    Selective -->|Yes| Stats
    
    Stats --> Analyze[Run ANALYZE]
    Analyze --> Retest[Test Query Again]
    
    Multiple --> Composite[Consider Composite Index]
    Composite --> Retest
    
    Create --> Retest
    Rewrite --> Retest
    
    Retest --> Better{Performance<br/>Improved?}
    
    Better -->|Yes| Monitor[Monitor in Production]
    Better -->|No| Advanced[Advanced Optimization]
    
    Advanced --> Partition[Consider Partitioning]
    Advanced --> Cache[Add Caching Layer]
    Advanced --> Denorm[Denormalize Data]
    
    Monitor --> Done[✅ Optimized]
    
    style Create fill:#2d5016
    style Monitor fill:#2d5016
    style Done fill:#2d5016
```

---

## 9. Partial Index Usage

Shows when partial indexes are beneficial.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Full Index"
        FI[Index on email<br/>Size: 100 MB<br/>All 1M rows]
        
        FQ1[Query: WHERE email = 'x'<br/>AND status = 'active']
        FQ2[Query: WHERE email = 'x'<br/>AND status = 'inactive']
        
        FQ1 -.->|Uses index| FI
        FQ2 -.->|Uses index| FI
        
        FNote[Indexes all rows<br/>including inactive 90%]
    end
    
    subgraph "Partial Index"
        PI[Index on email<br/>WHERE status = 'active'<br/>Size: 10 MB<br/>Only 100K rows]
        
        PQ1[Query: WHERE email = 'x'<br/>AND status = 'active']
        PQ2[Query: WHERE email = 'x'<br/>AND status = 'inactive']
        
        PQ1 -.->|Uses partial index| PI
        PQ2 -.->|Table scan| PT[Table]
        
        PNote[90% smaller<br/>Faster maintenance<br/>Optimized for active users]
    end
    
    style FI fill:#5d3a1a
    style PI fill:#2d5016
    style PNote fill:#2d5016
```

**Benefits**:

- Smaller index size (faster scans)
- Reduced maintenance overhead
- Optimized for specific query patterns

---

## 10. Index Maintenance Workflow

Process for maintaining healthy indexes over time.

```mermaid
%%{init: {'theme':'dark'}}%%
flowchart TD
    Start([Regular Maintenance]) --> Monitor[Monitor Index Usage]
    
    Monitor --> Check1{Unused<br/>Indexes?}
    Monitor --> Check2{Bloated<br/>Indexes?}
    Monitor --> Check3{Missing<br/>Indexes?}
    
    Check1 -->|Yes| Analyze1[Analyze Query Patterns]
    Analyze1 --> Decision1{Really<br/>Unused?}
    Decision1 -->|Yes| Drop[DROP INDEX]
    Decision1 -->|No| Keep1[Keep Index]
    
    Check2 -->|Yes| Measure[Measure Bloat %]
    Measure --> Threshold{Bloat > 30%?}
    Threshold -->|Yes| Reindex[REINDEX]
    Threshold -->|No| Keep2[Monitor]
    
    Check3 -->|Yes| SlowQuery[Identify Slow Queries]
    SlowQuery --> ExplainPlan[EXPLAIN ANALYZE]
    ExplainPlan --> CreateIdx[CREATE INDEX]
    
    Drop --> Verify1[Verify No Impact]
    Reindex --> Verify2[Verify Performance]
    CreateIdx --> Verify3[Measure Improvement]
    
    Verify1 --> Schedule[Schedule Next Check]
    Verify2 --> Schedule
    Verify3 --> Schedule
    Keep1 --> Schedule
    Keep2 --> Schedule
    
    Schedule --> End([Continue Monitoring])
    
    style Drop fill:#5d1a3a
    style Reindex fill:#5d3a1a
    style CreateIdx fill:#2d5016
    style End fill:#2d5016
```

---

## Summary

These diagrams illustrate:

1. **B-tree structure** and how it enables fast lookups
2. **Index vs table scan** performance comparison
3. **Covering indexes** eliminating table access
4. **Composite index** column order importance
5. **Query optimizer** decision process
6. **Index types** and their use cases
7. **Index selection** decision tree
8. **Query optimization** workflow
9. **Partial indexes** for specific workloads
10. **Index maintenance** best practices

Use these diagrams to understand how indexes work and how to optimize query performance.

---

**Related**: [Lesson Content](lesson.md) | [Code Examples](examples/)
