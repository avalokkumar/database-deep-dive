# Database Concepts & Models - Diagrams

This file contains all visual diagrams for understanding database concepts and models.

---

## 1. Relational Database Model (ER Diagram)

This diagram shows a typical relational database structure for an e-commerce system with proper relationships.

```mermaid
%%{init: {'theme':'dark'}}%%
erDiagram
    CUSTOMERS ||--o{ ORDERS : places
    ORDERS ||--|{ ORDER_ITEMS : contains
    PRODUCTS ||--o{ ORDER_ITEMS : "ordered in"
    CATEGORIES ||--o{ PRODUCTS : contains
    
    CUSTOMERS {
        int customer_id PK
        string email UK
        string name
        string phone
        timestamp created_at
    }
    
    ORDERS {
        int order_id PK
        int customer_id FK
        timestamp order_date
        decimal total_amount
        string status
    }
    
    PRODUCTS {
        int product_id PK
        int category_id FK
        string name
        decimal price
        int stock_quantity
        text description
    }
    
    ORDER_ITEMS {
        int order_item_id PK
        int order_id FK
        int product_id FK
        int quantity
        decimal unit_price
    }
    
    CATEGORIES {
        int category_id PK
        string name
        string description
    }
```

**Key Points**:

- `||--o{` represents one-to-many relationships
- `PK` = Primary Key, `FK` = Foreign Key, `UK` = Unique Key
- Each entity has a unique identifier (primary key)
- Foreign keys establish relationships between tables

---

## 2. Database Selection Decision Tree

This flowchart helps you choose the right database type based on your requirements.

```mermaid
%%{init: {'theme':'dark'}}%%
flowchart TD
    Start([Start: Choose Database]) --> Q1{Need ACID<br/>Transactions?}
    
    Q1 -->|Yes| Q2{Complex<br/>Relationships?}
    Q1 -->|No| Q3{Data Structure<br/>Known?}
    
    Q2 -->|Yes| RDBMS[✅ Relational Database<br/>PostgreSQL, MySQL]
    Q2 -->|No| Q4{High Write<br/>Volume?}
    
    Q3 -->|Yes, Structured| Q5{Need<br/>Scalability?}
    Q3 -->|No, Flexible| DOC[✅ Document Database<br/>MongoDB, CouchDB]
    
    Q4 -->|Yes| TIMESERIES[✅ Time-Series DB<br/>InfluxDB, TimescaleDB]
    Q4 -->|No| RDBMS
    
    Q5 -->|Horizontal| Q6{Access<br/>Pattern?}
    Q5 -->|Vertical| RDBMS
    
    Q6 -->|Key Lookup| KV[✅ Key-Value Store<br/>Redis, DynamoDB]
    Q6 -->|Graph Traversal| GRAPH[✅ Graph Database<br/>Neo4j, Neptune]
    Q6 -->|Analytics| COLUMN[✅ Column Store<br/>Cassandra, HBase]
    
    style RDBMS fill:#2d5016
    style DOC fill:#1a3a5d
    style KV fill:#5d3a1a
    style GRAPH fill:#3a1a5d
    style COLUMN fill:#5d3a1a
    style TIMESERIES fill:#1a5d3a
```

**Decision Factors**:

- **ACID Requirements**: Financial transactions need strong consistency
- **Relationships**: Complex joins favor relational databases
- **Scalability**: Horizontal scaling favors NoSQL
- **Access Patterns**: Key lookups, graph traversals, or analytics

---

## 3. Database Types Comparison

Visual comparison of different database structures and their data organization.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Relational (PostgreSQL)"
        R1[Users Table]
        R2[Orders Table]
        R3[Products Table]
        R1 -->|Foreign Key| R2
        R2 -->|Foreign Key| R3
    end
    
    subgraph "Document (MongoDB)"
        D1["{<br/>  user_id: 1,<br/>  name: 'Alice',<br/>  orders: [...]<br/>}"]
        D2["{<br/>  user_id: 2,<br/>  name: 'Bob',<br/>  orders: [...]<br/>}"]
    end
    
    subgraph "Key-Value (Redis)"
        K1["user:1 → {data}"]
        K2["user:2 → {data}"]
        K3["session:abc → {data}"]
    end
    
    subgraph "Graph (Neo4j)"
        G1((Alice))
        G2((Bob))
        G3((Product))
        G1 -->|FRIEND_OF| G2
        G1 -->|PURCHASED| G3
        G2 -->|PURCHASED| G3
    end
    
    style R1 fill:#2d5016
    style R2 fill:#2d5016
    style R3 fill:#2d5016
    style D1 fill:#1a3a5d
    style D2 fill:#1a3a5d
    style K1 fill:#5d3a1a
    style K2 fill:#5d3a1a
    style K3 fill:#5d3a1a
    style G1 fill:#3a1a5d
    style G2 fill:#3a1a5d
    style G3 fill:#3a1a5d
```

---

## 4. Normalization Process (State Diagram)

Shows the progression through normal forms with examples.

```mermaid
%%{init: {'theme':'dark'}}%%
stateDiagram-v2
    [*] --> Unnormalized: Raw Data
    
    Unnormalized --> FirstNF: Remove<br/>Repeating Groups
    note right of FirstNF
        Each cell contains<br/>
        atomic values
    end note
    
    FirstNF --> SecondNF: Remove<br/>Partial Dependencies
    note right of SecondNF
        All non-key attributes<br/>
        depend on entire key
    end note
    
    SecondNF --> ThirdNF: Remove<br/>Transitive Dependencies
    note right of ThirdNF
        No non-key attribute<br/>
        depends on another<br/>
        non-key attribute
    end note
    
    ThirdNF --> BCNF: Ensure All<br/>Determinants are Keys
    note right of BCNF
        Every determinant<br/>
        is a candidate key
    end note
    
    BCNF --> FourthNF: Remove<br/>Multi-valued Dependencies
    note right of FourthNF
        No independent<br/>
        multi-valued facts
    end note
    
    FourthNF --> FifthNF: Remove<br/>Join Dependencies
    note right of FifthNF
        Cannot decompose<br/>
        without losing info
    end note
    
    FifthNF --> [*]: Fully Normalized
    
    ThirdNF --> Denormalized: Performance<br/>Optimization
    note left of Denormalized
        Strategic redundancy<br/>
        for faster reads
    end note
```

---

## 5. Normalization Example: 1NF to 3NF

Step-by-step transformation showing how to normalize data.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Unnormalized"
        U["| customer_id | name | phones | orders |<br/>|-------------|------|--------|--------|<br/>| 1 | Alice | 555-1234, 555-5678 | Order1, Order2 |"]
    end
    
    subgraph "First Normal Form (1NF)"
        F1["Customers<br/>| customer_id | name |<br/>|-------------|------|<br/>| 1 | Alice |"]
        F2["Customer_Phones<br/>| customer_id | phone |<br/>|-------------|----------|<br/>| 1 | 555-1234 |<br/>| 1 | 555-5678 |"]
        F3["Customer_Orders<br/>| customer_id | order_id |<br/>|-------------|----------|<br/>| 1 | Order1 |<br/>| 1 | Order2 |"]
    end
    
    subgraph "Second Normal Form (2NF)"
        S1["Customers<br/>| customer_id PK | name |"]
        S2["Phones<br/>| customer_id FK | phone |"]
        S3["Orders<br/>| order_id PK | customer_id FK |"]
    end
    
    subgraph "Third Normal Form (3NF)"
        T1["Customers<br/>| customer_id PK | name |"]
        T2["Phones<br/>| phone_id PK | customer_id FK | phone |"]
        T3["Orders<br/>| order_id PK | customer_id FK | order_date |"]
        T4["Order_Items<br/>| item_id PK | order_id FK | product_id FK |"]
    end
    
    U --> F1
    U --> F2
    U --> F3
    
    F1 --> S1
    F2 --> S2
    F3 --> S3
    
    S1 --> T1
    S2 --> T2
    S3 --> T3
    S3 --> T4
    
    style U fill:#5d1a3a
    style F1 fill:#5d3a1a
    style F2 fill:#5d3a1a
    style F3 fill:#5d3a1a
    style S1 fill:#3a5d1a
    style S2 fill:#3a5d1a
    style S3 fill:#3a5d1a
    style T1 fill:#2d5016
    style T2 fill:#2d5016
    style T3 fill:#2d5016
    style T4 fill:#2d5016
```

---

## 6. Polyglot Persistence Architecture

Shows how different databases work together in a modern application.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Application Layer"
        APP[E-commerce Application]
    end
    
    subgraph "Data Layer"
        APP --> PG[(PostgreSQL<br/>Orders & Payments<br/>ACID Transactions)]
        APP --> MONGO[(MongoDB<br/>Product Catalog<br/>Flexible Schema)]
        APP --> REDIS[(Redis<br/>Session & Cache<br/>Fast Access)]
        APP --> ES[(Elasticsearch<br/>Product Search<br/>Full-Text)]
        APP --> NEO[(Neo4j<br/>Recommendations<br/>Graph Queries)]
    end
    
    subgraph "Sync Layer"
        PG -.->|CDC| KAFKA[Kafka<br/>Event Stream]
        MONGO -.->|Change Stream| KAFKA
        KAFKA -.->|Update| ES
        KAFKA -.->|Update| NEO
    end
    
    style APP fill:#1a3a5d
    style PG fill:#2d5016
    style MONGO fill:#3a5d1a
    style REDIS fill:#5d3a1a
    style ES fill:#5d1a3a
    style NEO fill:#3a1a5d
    style KAFKA fill:#5d3a1a
```

**Components**:

- **PostgreSQL**: Transactional data (orders, payments)
- **MongoDB**: Product catalog with varying attributes
- **Redis**: Session storage and caching layer
- **Elasticsearch**: Full-text search for products
- **Neo4j**: Recommendation engine using graph relationships
- **Kafka**: Event streaming for data synchronization

---

## 7. CAP Theorem Visualization

Shows the trade-offs between Consistency, Availability, and Partition Tolerance.

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "CAP Theorem"
        C[Consistency<br/>All nodes see<br/>same data]
        A[Availability<br/>Every request<br/>gets response]
        P[Partition Tolerance<br/>System works despite<br/>network failures]
        
        C ---|CP Systems| P
        A ---|AP Systems| P
        C ---|CA Systems<br/>Single Node Only| A
    end
    
    subgraph "CP Databases"
        CP1[MongoDB]
        CP2[HBase]
        CP3[Redis]
        CP4[Consul]
    end
    
    subgraph "AP Databases"
        AP1[Cassandra]
        AP2[DynamoDB]
        AP3[CouchDB]
        AP4[Riak]
    end
    
    subgraph "CA Databases"
        CA1[PostgreSQL<br/>Single Node]
        CA2[MySQL<br/>Single Node]
    end
    
    C --> CP1
    P --> CP1
    
    A --> AP1
    P --> AP1
    
    C --> CA1
    A --> CA1
    
    style C fill:#2d5016
    style A fill:#1a3a5d
    style P fill:#5d3a1a
    style CP1 fill:#2d5016
    style CP2 fill:#2d5016
    style CP3 fill:#2d5016
    style CP4 fill:#2d5016
    style AP1 fill:#1a3a5d
    style AP2 fill:#1a3a5d
    style AP3 fill:#1a3a5d
    style AP4 fill:#1a3a5d
    style CA1 fill:#5d3a1a
    style CA2 fill:#5d3a1a
```

**Key Insights**:

- **CP Systems**: Sacrifice availability for consistency (good for financial data)
- **AP Systems**: Sacrifice consistency for availability (good for social media)
- **CA Systems**: Only possible without network partitions (single-node systems)

---

## 8. Schema Evolution Strategy

Flowchart showing how to handle schema changes over time.

```mermaid
%%{init: {'theme':'dark'}}%%
flowchart TD
    Start([Schema Change Needed]) --> Assess{Breaking<br/>Change?}
    
    Assess -->|Yes| Strategy1{Can Use<br/>Versioning?}
    Assess -->|No| AddField[Add New Field<br/>with Default Value]
    
    Strategy1 -->|Yes| Version[API Versioning<br/>v1, v2, v3]
    Strategy1 -->|No| Migration{Migration<br/>Possible?}
    
    Migration -->|Yes| Plan[Plan Migration]
    Migration -->|No| Redesign[Redesign Approach]
    
    Plan --> Backup[Backup Data]
    Backup --> Test[Test on Staging]
    Test --> Execute{Tests<br/>Pass?}
    
    Execute -->|Yes| Deploy[Deploy to Production]
    Execute -->|No| Rollback[Rollback & Fix]
    
    Deploy --> Monitor[Monitor Performance]
    Monitor --> Done([Complete])
    
    AddField --> Test
    Version --> Test
    Rollback --> Plan
    Redesign --> Start
    
    style Start fill:#1a3a5d
    style Deploy fill:#2d5016
    style Rollback fill:#5d1a3a
    style Done fill:#2d5016
```

---

## Summary

These diagrams illustrate:

1. **Relational structure** with proper entity relationships
2. **Decision-making process** for database selection
3. **Comparison** of different database types
4. **Normalization progression** through normal forms
5. **Practical example** of normalization steps
6. **Polyglot persistence** in modern architectures
7. **CAP theorem** trade-offs
8. **Schema evolution** strategies

Use these diagrams as visual references when designing your database architecture.

---

**Related**: [Lesson Content](lesson.md) | [Code Examples](examples/)
