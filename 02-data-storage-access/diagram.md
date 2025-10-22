# Data Storage & Access - Diagrams

This file contains all visual diagrams for understanding data storage and access patterns.

---

## 1. Row-Oriented vs Column-Oriented Storage

Comparison of how data is physically organized on disk.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Row-Oriented Storage"
        R1["Disk Block 1<br/>Row 1: id=1, name='Alice', age=28, city='NYC'"]
        R2["Disk Block 2<br/>Row 2: id=2, name='Bob', age=32, city='LA'"]
        R3["Disk Block 3<br/>Row 3: id=3, name='Carol', age=25, city='NYC'"]
        
        RQ["Query: SELECT name, age<br/>FROM users WHERE city='NYC'"]
        RQ -->|Read 2 full blocks| R1
        RQ -->|Skip| R2
        RQ -->|Read 1 full block| R3
    end
    
    subgraph "Column-Oriented Storage"
        C1["Block 1: id<br/>[1, 2, 3, 4, 5...]"]
        C2["Block 2: name<br/>['Alice', 'Bob', 'Carol'...]"]
        C3["Block 3: age<br/>[28, 32, 25...]"]
        C4["Block 4: city<br/>['NYC', 'LA', 'NYC'...]"]
        
        CQ["Query: SELECT name, age<br/>FROM users WHERE city='NYC'"]
        CQ -->|Read| C2
        CQ -->|Read| C3
        CQ -->|Read| C4
        CQ -.->|Skip| C1
    end
    
    style R1 fill:#2d5016
    style R2 fill:#5d3a1a
    style R3 fill:#2d5016
    style C2 fill:#1a3a5d
    style C3 fill:#1a3a5d
    style C4 fill:#1a3a5d
```

**Key Insight**: Column-oriented storage reads only required columns, reducing I/O for analytical queries.

---

## 2. Storage Engine Architecture

High-level architecture showing components of a storage engine.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Storage Engine Components"
        APP[Application]
        
        SQL[SQL Parser]
        QE[Query Executor]
        
        BP[Buffer Pool<br/>In-Memory Cache]
        
        WAL[Write-Ahead Log<br/>Sequential Writes]
        
        DM[Data Manager]
        
        DISK[(Disk Storage<br/>Data Files)]
        
        APP --> SQL
        SQL --> QE
        
        QE -->|Read| BP
        QE -->|Write| BP
        
        BP -->|Cache Miss| DM
        BP -->|Dirty Pages| DM
        
        QE -->|Log Changes| WAL
        WAL -->|Flush| DISK
        
        DM -->|Read/Write| DISK
        
        BP -.->|Hot Data| BP
    end
    
    style BP fill:#2d5016
    style WAL fill:#1a3a5d
    style DISK fill:#5d3a1a
```

---

## 3. Write Path with WAL

Sequence diagram showing how writes are processed with Write-Ahead Logging.

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant App as Application
    participant QE as Query Executor
    participant WAL as Write-Ahead Log
    participant BP as Buffer Pool
    participant Disk as Disk Storage
    
    App->>QE: INSERT INTO users VALUES (...)
    activate QE
    
    QE->>QE: Validate & Parse
    QE->>QE: Acquire Locks
    
    Note over QE,WAL: Step 1: Write to WAL (durability)
    QE->>WAL: Append log record
    activate WAL
    WAL->>Disk: Write log (sequential)
    Disk-->>WAL: fsync complete
    WAL-->>QE: Log persisted (LSN: 1000)
    deactivate WAL
    
    Note over QE,BP: Step 2: Update in-memory buffer
    QE->>BP: Modify page in buffer
    activate BP
    BP->>BP: Mark page as dirty
    BP-->>QE: Page updated
    deactivate BP
    
    QE->>QE: Release Locks
    QE-->>App: Success (committed)
    deactivate QE
    
    Note over BP,Disk: Step 3: Background checkpoint
    BP->>Disk: Flush dirty pages (async)
    Disk-->>BP: Write complete
```

**Key Points**:

- WAL write is synchronous (durability)
- Buffer pool update is in-memory (fast)
- Disk write happens asynchronously (performance)

---

## 4. Read Path with Buffer Pool

Sequence diagram showing how reads are processed with caching.

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant App as Application
    participant QE as Query Executor
    participant BP as Buffer Pool
    participant Disk as Disk Storage
    
    Note over App,Disk: Scenario 1: Cache Hit
    App->>QE: SELECT * FROM users WHERE id = 1
    activate QE
    QE->>BP: Request page containing row
    activate BP
    BP->>BP: Check hash table
    BP-->>QE: Page found (cache hit!)
    deactivate BP
    QE-->>App: Return data (fast!)
    deactivate QE
    
    Note over App,Disk: Scenario 2: Cache Miss
    App->>QE: SELECT * FROM users WHERE id = 1000
    activate QE
    QE->>BP: Request page containing row
    activate BP
    BP->>BP: Check hash table
    BP->>BP: Page not found (cache miss)
    
    BP->>BP: Find victim page (LRU)
    BP->>Disk: Evict dirty page if needed
    
    BP->>Disk: Read required page
    activate Disk
    Disk-->>BP: Page data
    deactivate Disk
    
    BP->>BP: Store in buffer pool
    BP-->>QE: Page loaded
    deactivate BP
    QE-->>App: Return data (slower)
    deactivate QE
```

---

## 5. Page Organization

Detailed structure of a database page.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Database Page Structure (8KB)"
        PH["Page Header (24 bytes)<br/>- Page ID<br/>- LSN (Log Sequence Number)<br/>- Checksum<br/>- Free space pointer<br/>- Flags"]
        
        IP["Item Pointers Array<br/>- Offset 1 → Tuple 1<br/>- Offset 2 → Tuple 2<br/>- Offset 3 → Tuple 3<br/>- ..."]
        
        FS["Free Space<br/>(Available for new data)"]
        
        TD["Tuple Data<br/>┌─────────────────┐<br/>│ Tuple 3         │<br/>├─────────────────┤<br/>│ Tuple 2         │<br/>├─────────────────┤<br/>│ Tuple 1         │<br/>└─────────────────┘"]
        
        SS["Special Space<br/>(Index-specific data)"]
        
        PH --> IP
        IP --> FS
        FS --> TD
        TD --> SS
    end
    
    style PH fill:#2d5016
    style IP fill:#1a3a5d
    style FS fill:#5d3a1a
    style TD fill:#3a5d1a
    style SS fill:#5d1a3a
```

**Layout Details**:

- **Header**: Metadata about the page
- **Item Pointers**: Indirect pointers to tuples (allows reordering)
- **Free Space**: Grows/shrinks as tuples added/removed
- **Tuple Data**: Actual row data (grows from bottom up)
- **Special Space**: Used by indexes for additional metadata

---

## 6. LSM-Tree Architecture

Structure and operation of Log-Structured Merge-tree storage.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "LSM-Tree Write Path"
        W[Write Request]
        
        MT[MemTable<br/>In-Memory<br/>Sorted Tree]
        
        WAL_LSM[Write-Ahead Log<br/>Durability]
        
        W --> MT
        W --> WAL_LSM
        
        MT -->|Full| L0
        
        L0["Level 0 (Disk)<br/>SSTable 1: [1-100]<br/>SSTable 2: [50-150]<br/>SSTable 3: [80-200]<br/>(Overlapping ranges)"]
        
        L0 -->|Compaction| L1
        
        L1["Level 1 (Disk)<br/>SSTable 1: [1-100]<br/>SSTable 2: [101-200]<br/>SSTable 3: [201-300]<br/>(Non-overlapping)"]
        
        L1 -->|Compaction| L2
        
        L2["Level 2 (Disk)<br/>SSTable 1: [1-1000]<br/>SSTable 2: [1001-2000]<br/>(Larger, non-overlapping)"]
    end
    
    subgraph "Read Path"
        R[Read Request]
        
        R -->|1. Check| MT
        R -->|2. Check| L0
        R -->|3. Check| L1
        R -->|4. Check| L2
        
        BF[Bloom Filters<br/>Skip non-matching SSTables]
        
        R -.->|Use| BF
    end
    
    style MT fill:#2d5016
    style L0 fill:#1a3a5d
    style L1 fill:#5d3a1a
    style L2 fill:#3a5d1a
    style BF fill:#5d1a3a
```

**Compaction Process**:

1. Select SSTables to merge
2. Read and merge sorted data
3. Write new SSTable
4. Delete old SSTables

---

## 7. B-Tree vs LSM-Tree Comparison

Visual comparison of update operations.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "B-Tree Update (In-Place)"
        BT_W[Write: key=50, value=X]
        
        BT_ROOT[Root Node]
        BT_INT[Internal Node]
        BT_LEAF[Leaf Node<br/>Contains key=50]
        
        BT_W -->|1. Traverse| BT_ROOT
        BT_ROOT -->|2. Navigate| BT_INT
        BT_INT -->|3. Find| BT_LEAF
        BT_LEAF -->|4. Update in-place| BT_LEAF
        
        BT_LEAF -.->|Write entire page| BT_DISK[(Disk)]
    end
    
    subgraph "LSM-Tree Update (Append)"
        LSM_W[Write: key=50, value=X]
        
        LSM_MT[MemTable]
        LSM_WAL[WAL]
        
        LSM_W -->|1. Append| LSM_MT
        LSM_W -->|2. Log| LSM_WAL
        
        LSM_MT -.->|Later: Flush| LSM_L0[Level 0<br/>New SSTable]
        LSM_L0 -.->|Later: Compact| LSM_L1[Level 1]
    end
    
    style BT_LEAF fill:#5d3a1a
    style BT_DISK fill:#5d1a3a
    style LSM_MT fill:#2d5016
    style LSM_WAL fill:#1a3a5d
```

**Trade-offs**:

- **B-Tree**: Fast reads, slower writes (random I/O)
- **LSM-Tree**: Fast writes, slower reads (multiple levels)

---

## 8. Compression Techniques

Visual representation of different compression methods.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Dictionary Encoding"
        DE_ORIG["Original Data<br/>USA, USA, Canada, USA, Mexico, USA"]
        DE_DICT["Dictionary<br/>0: USA<br/>1: Canada<br/>2: Mexico"]
        DE_ENC["Encoded<br/>[0, 0, 1, 0, 2, 0]"]
        
        DE_ORIG --> DE_DICT
        DE_DICT --> DE_ENC
    end
    
    subgraph "Run-Length Encoding"
        RLE_ORIG["Original<br/>[1,1,1,1,2,2,3,3,3,3,3]"]
        RLE_ENC["Encoded<br/>[(1,4), (2,2), (3,5)]"]
        
        RLE_ORIG --> RLE_ENC
    end
    
    subgraph "Delta Encoding"
        DELTA_ORIG["Original<br/>[1000, 1001, 1002, 1003, 1004]"]
        DELTA_ENC["Encoded<br/>[1000, +1, +1, +1, +1]"]
        
        DELTA_ORIG --> DELTA_ENC
    end
    
    subgraph "Bit Packing"
        BP_ORIG["Original (32-bit)<br/>[5, 10, 15, 20, 25]"]
        BP_ENC["Packed (5-bit)<br/>[00101, 01010, 01111, 10100, 11001]"]
        
        BP_ORIG --> BP_ENC
    end
    
    style DE_ENC fill:#2d5016
    style RLE_ENC fill:#1a3a5d
    style DELTA_ENC fill:#5d3a1a
    style BP_ENC fill:#3a5d1a
```

**Compression Ratios**:

- Dictionary: 50-90% for categorical data
- RLE: 70-95% for sorted/repeated data
- Delta: 50-75% for sequential data
- Bit Packing: 60-85% for small integers

---

## 9. Access Pattern Optimization

Flowchart for choosing optimal access strategy.

```mermaid
%%{init: {'theme':'dark'}}%%
flowchart TD
    Start([Query Analysis]) --> Type{Query Type?}
    
    Type -->|Point Query| PK{Has Primary Key?}
    Type -->|Range Query| Sorted{Data Sorted?}
    Type -->|Aggregation| Columns{Few Columns?}
    Type -->|Full Scan| Size{Table Size?}
    
    PK -->|Yes| Clustered[Use Clustered Index<br/>1-2 I/O operations]
    PK -->|No| Secondary[Use Secondary Index<br/>2-3 I/O operations]
    
    Sorted -->|Yes| Sequential[Sequential Scan<br/>Very fast on SSD/HDD]
    Sorted -->|No| IndexScan[Index Range Scan<br/>Use B-tree index]
    
    Columns -->|Yes| ColumnStore[Column-Oriented Storage<br/>Read only needed columns]
    Columns -->|No| RowStore[Row-Oriented Storage<br/>Full row access]
    
    Size -->|Small| Memory[Load to Memory<br/>Parallel scan]
    Size -->|Large| Partition[Partition Pruning<br/>Scan only relevant partitions]
    
    style Clustered fill:#2d5016
    style Sequential fill:#2d5016
    style ColumnStore fill:#2d5016
    style Memory fill:#2d5016
```

---

## Summary

These diagrams illustrate:

1. **Physical storage differences** between row and column orientation
2. **Storage engine architecture** with buffer pool and WAL
3. **Write path** ensuring durability through WAL
4. **Read path** with caching optimization
5. **Page structure** and internal organization
6. **LSM-tree architecture** for write-optimized storage
7. **B-tree vs LSM-tree** trade-offs
8. **Compression techniques** for space efficiency
9. **Access pattern optimization** strategies

Use these diagrams to understand how databases physically store and retrieve data.

---

**Related**: [Lesson Content](lesson.md) | [Code Examples](examples/)
