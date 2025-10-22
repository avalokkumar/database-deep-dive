# Database Concepts & Models

## Introduction

Database models represent different approaches to organizing, storing, and accessing data. Understanding these models is fundamental to choosing the right database for your application. The evolution from hierarchical databases to modern distributed systems reflects changing requirements for scalability, flexibility, and performance.

**Real-World Relevance**: Companies like Netflix use multiple database models (polyglot persistence) - relational databases for billing, document databases for content metadata, and graph databases for recommendations. Choosing the wrong model can lead to performance bottlenecks, increased costs, and maintenance nightmares.

---

## 🟢 Basic Level

### Relational Databases (RDBMS)

**What They Are**: Relational databases organize data into tables (relations) with rows and columns. Data is structured with predefined schemas, and relationships between tables are established through foreign keys.

**Key Characteristics**:
- **Structured Schema**: Tables have fixed columns with defined data types
- **ACID Compliance**: Ensures data integrity through transactions
- **SQL Language**: Standardized query language for data manipulation
- **Relationships**: Foreign keys link related data across tables

**When to Use**:
- Financial systems requiring strict consistency
- Applications with complex relationships (e-commerce, ERP)
- When data structure is well-defined and stable
- Need for complex queries and joins

**Popular Examples**: PostgreSQL, MySQL, Oracle, SQL Server

**Simple Example**:
```sql
-- Users table
CREATE TABLE users (
    id SERIAL PRIMARY KEY,
    email VARCHAR(255) UNIQUE NOT NULL,
    name VARCHAR(255) NOT NULL
);

-- Orders table with foreign key
CREATE TABLE orders (
    id SERIAL PRIMARY KEY,
    user_id INTEGER REFERENCES users(id),
    total DECIMAL(10, 2),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```

### NoSQL Databases

**What They Are**: NoSQL (Not Only SQL) databases provide flexible, schema-less data storage optimized for specific use cases. They sacrifice some ACID properties for scalability and performance.

**Key Types**:

1. **Document Databases**
   - Store data as JSON-like documents
   - Flexible schema within collections
   - Examples: MongoDB, CouchDB
   - Use case: Content management, catalogs

2. **Key-Value Stores**
   - Simple key-value pairs
   - Extremely fast lookups
   - Examples: Redis, DynamoDB
   - Use case: Caching, session storage

3. **Column-Family Stores**
   - Data organized by columns, not rows
   - Optimized for analytical queries
   - Examples: Cassandra, HBase
   - Use case: Time-series data, analytics

4. **Graph Databases**
   - Nodes and edges represent entities and relationships
   - Optimized for traversing relationships
   - Examples: Neo4j, Amazon Neptune
   - Use case: Social networks, recommendation engines

**When to Use NoSQL**:
- Need horizontal scalability
- Flexible or evolving data structures
- High-volume, high-velocity data
- Specific access patterns (key lookups, graph traversals)

### Data Models Comparison

| Aspect | Relational | Document | Key-Value | Graph |
|--------|-----------|----------|-----------|-------|
| **Schema** | Fixed | Flexible | None | Flexible |
| **Scalability** | Vertical | Horizontal | Horizontal | Vertical/Horizontal |
| **Consistency** | Strong | Eventual | Eventual | Strong |
| **Query Complexity** | High | Medium | Low | High (relationships) |
| **Best For** | Transactions | Content | Caching | Relationships |

---

## 🟡 Intermediate Level

### Schema Design Principles

**Schema**: A blueprint defining how data is organized, including tables, columns, data types, and relationships.

**Schema-less Storage**: NoSQL databases that don't enforce a predefined structure, allowing documents in the same collection to have different fields.

#### Relational Schema Design

**Best Practices**:
1. **Identify Entities**: Determine main objects (users, products, orders)
2. **Define Relationships**: One-to-one, one-to-many, many-to-many
3. **Choose Primary Keys**: Unique identifiers for each record
4. **Establish Foreign Keys**: Link related tables
5. **Apply Normalization**: Reduce redundancy (see below)

**Example: E-commerce Schema**
```sql
-- Customers
CREATE TABLE customers (
    customer_id SERIAL PRIMARY KEY,
    email VARCHAR(255) UNIQUE NOT NULL,
    name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Products
CREATE TABLE products (
    product_id SERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    price DECIMAL(10, 2) NOT NULL,
    stock_quantity INTEGER DEFAULT 0
);

-- Orders
CREATE TABLE orders (
    order_id SERIAL PRIMARY KEY,
    customer_id INTEGER REFERENCES customers(customer_id),
    order_date TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    total_amount DECIMAL(10, 2) NOT NULL,
    status VARCHAR(50) DEFAULT 'pending'
);

-- Order Items (many-to-many relationship)
CREATE TABLE order_items (
    order_item_id SERIAL PRIMARY KEY,
    order_id INTEGER REFERENCES orders(order_id),
    product_id INTEGER REFERENCES products(product_id),
    quantity INTEGER NOT NULL,
    unit_price DECIMAL(10, 2) NOT NULL
);
```

### Normalization

**Purpose**: Organize data to reduce redundancy and improve data integrity.

#### First Normal Form (1NF)
**Rule**: Each column contains atomic (indivisible) values, and each row is unique.

**Before 1NF** (❌ Bad):
```
| customer_id | name  | phones              |
|-------------|-------|---------------------|
| 1           | Alice | 555-1234, 555-5678  |
```

**After 1NF** (✅ Good):
```
| customer_id | name  | phone     |
|-------------|-------|-----------|
| 1           | Alice | 555-1234  |
| 1           | Alice | 555-5678  |
```

#### Second Normal Form (2NF)
**Rule**: Must be in 1NF, and all non-key columns must depend on the entire primary key (no partial dependencies).

**Before 2NF** (❌ Bad):
```
| order_id | product_id | product_name | quantity |
|----------|------------|--------------|----------|
| 1        | 101        | Laptop       | 2        |
```
*Problem*: `product_name` depends only on `product_id`, not the full key `(order_id, product_id)`

**After 2NF** (✅ Good):
```
-- Order Items
| order_id | product_id | quantity |

-- Products
| product_id | product_name |
```

#### Third Normal Form (3NF)
**Rule**: Must be in 2NF, and no transitive dependencies (non-key columns shouldn't depend on other non-key columns).

**Before 3NF** (❌ Bad):
```
| employee_id | name  | department_id | department_name |
|-------------|-------|---------------|-----------------|
| 1           | Alice | 10            | Engineering     |
```
*Problem*: `department_name` depends on `department_id`, not directly on `employee_id`

**After 3NF** (✅ Good):
```
-- Employees
| employee_id | name  | department_id |

-- Departments
| department_id | department_name |
```

### Denormalization

**When to Denormalize**: Sometimes we intentionally add redundancy to improve read performance.

**Trade-offs**:
- ✅ **Pros**: Faster reads, fewer joins, simpler queries
- ❌ **Cons**: Data redundancy, update anomalies, more storage

**Example**: Storing customer name in orders table
```sql
CREATE TABLE orders (
    order_id SERIAL PRIMARY KEY,
    customer_id INTEGER REFERENCES customers(customer_id),
    customer_name VARCHAR(255), -- Denormalized!
    order_date TIMESTAMP,
    total_amount DECIMAL(10, 2)
);
```

**Why**: Avoid joining with customers table for every order display. Accept that customer name changes won't automatically update in historical orders.

### Document vs Relational Trade-offs

**Relational Strengths**:
- Strong consistency guarantees
- Complex queries with joins
- Data integrity through constraints
- Mature tooling and expertise

**Document Database Strengths**:
- Flexible schema for evolving data
- Natural fit for object-oriented programming
- Horizontal scalability
- Faster development for certain use cases

**Hybrid Approach Example**:
```javascript
// MongoDB document - embedded approach
{
  "_id": ObjectId("..."),
  "customer_id": 12345,
  "email": "alice@example.com",
  "name": "Alice Johnson",
  "orders": [
    {
      "order_id": 1,
      "date": ISODate("2024-01-15"),
      "items": [
        { "product": "Laptop", "price": 999.99, "qty": 1 },
        { "product": "Mouse", "price": 29.99, "qty": 2 }
      ],
      "total": 1059.97
    }
  ]
}
```

---

## 🔴 Advanced Level

### Polyglot Persistence

**Definition**: Using multiple database technologies within a single application, choosing the best tool for each specific use case.

**Strategy**:
1. **Identify Data Patterns**: Transactional, analytical, caching, search
2. **Choose Appropriate Stores**: Match database to access pattern
3. **Manage Consistency**: Handle data synchronization across stores
4. **Operational Complexity**: Balance benefits vs maintenance overhead

**Real-World Example: E-commerce Platform**

```
┌─────────────────────────────────────────────────────┐
│                   Application Layer                  │
└─────────────────────────────────────────────────────┘
           │              │              │
    ┌──────┴──────┐ ┌────┴────┐ ┌──────┴──────┐
    │             │ │         │ │             │
    ▼             ▼ ▼         ▼ ▼             ▼
┌─────────┐  ┌─────────┐  ┌─────────┐  ┌─────────┐
│PostgreSQL│  │ MongoDB │  │  Redis  │  │Elasticsearch│
│         │  │         │  │         │  │         │
│ Orders  │  │ Product │  │ Session │  │ Product │
│ Payments│  │ Catalog │  │  Cache  │  │ Search  │
│ Users   │  │ Reviews │  │ Cart    │  │ Logs    │
└─────────┘  └─────────┘  └─────────┘  └─────────┘
```

**Use Case Breakdown**:
- **PostgreSQL**: Orders, payments (ACID transactions required)
- **MongoDB**: Product catalog (flexible schema for varied products)
- **Redis**: Session storage, shopping cart (fast access)
- **Elasticsearch**: Product search, log analysis (full-text search)

### Advanced Normalization Forms

#### Boyce-Codd Normal Form (BCNF)
**Rule**: Stronger version of 3NF. Every determinant must be a candidate key.

**Example Violation**:
```
| student_id | course_id | instructor | instructor_office |
|------------|-----------|------------|-------------------|
| 1          | CS101     | Dr. Smith  | Room 301          |
```

*Problem*: `instructor` determines `instructor_office`, but `instructor` is not a candidate key.

**Solution**: Split into separate tables
```
-- Student Courses
| student_id | course_id | instructor |

-- Instructors
| instructor | instructor_office |
```

#### Fourth Normal Form (4NF)
**Rule**: No multi-valued dependencies. A record shouldn't contain two or more independent multi-valued facts.

**Example Violation**:
```
| employee | skill      | language  |
|----------|------------|-----------|
| Alice    | Java       | English   |
| Alice    | Java       | Spanish   |
| Alice    | Python     | English   |
| Alice    | Python     | Spanish   |
```

*Problem*: Skills and languages are independent but create combinatorial explosion.

**Solution**: Separate tables
```
-- Employee Skills
| employee | skill  |

-- Employee Languages
| employee | language |
```

#### Fifth Normal Form (5NF)
**Rule**: No join dependencies. Table cannot be decomposed into smaller tables without losing information.

**Practical Note**: 5NF is rarely needed in practice. Most applications stop at 3NF or BCNF.

### Hybrid Database Approaches

#### PostgreSQL with JSONB
**Best of Both Worlds**: Relational structure with document flexibility

```sql
CREATE TABLE products (
    product_id SERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    price DECIMAL(10, 2) NOT NULL,
    category VARCHAR(100),
    -- Flexible attributes as JSONB
    attributes JSONB,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Insert with flexible attributes
INSERT INTO products (name, price, category, attributes) VALUES
    ('Laptop', 999.99, 'Electronics', 
     '{"brand": "Dell", "ram": "16GB", "storage": "512GB SSD"}'),
    ('T-Shirt', 29.99, 'Clothing',
     '{"size": "M", "color": "Blue", "material": "Cotton"}');

-- Query JSONB fields
SELECT name, price, attributes->>'brand' AS brand
FROM products
WHERE attributes->>'ram' = '16GB';

-- Index JSONB fields
CREATE INDEX idx_product_attributes ON products USING GIN (attributes);
```

**Benefits**:
- Maintain relational integrity for core fields
- Flexibility for varying attributes
- ACID transactions
- Powerful JSONB operators and indexing

### CAP Theorem and Database Choice

**CAP Theorem**: In a distributed system, you can only guarantee 2 of 3:
- **Consistency**: All nodes see the same data
- **Availability**: Every request receives a response
- **Partition Tolerance**: System continues despite network failures

**Database Classifications**:
- **CP Systems** (Consistency + Partition Tolerance): MongoDB, HBase, Redis
- **AP Systems** (Availability + Partition Tolerance): Cassandra, DynamoDB, CouchDB
- **CA Systems** (Consistency + Availability): Traditional RDBMS (single node)

**Choosing Based on Requirements**:

```
High Consistency Required?
    ├─ Yes → Financial systems → PostgreSQL (CP)
    └─ No → Can tolerate eventual consistency?
            ├─ Yes → High availability needed?
            │       ├─ Yes → Cassandra (AP)
            │       └─ No → MongoDB (CP)
            └─ No → PostgreSQL (CP)
```

---

## Best Practices

### 1. Start with Requirements
- Identify access patterns before choosing a database
- Consider read/write ratios
- Understand consistency requirements
- Plan for scale from day one

### 2. Don't Over-Normalize
- Stop at 3NF for most applications
- Denormalize strategically for performance
- Use materialized views for complex aggregations

### 3. Use the Right Tool
- Don't force relational patterns into NoSQL
- Don't use NoSQL just because it's trendy
- Consider operational expertise

### 4. Plan for Evolution
- Design schemas that can grow
- Use versioning for schema changes
- Consider backward compatibility

---

## Common Anti-Patterns

❌ **EAV (Entity-Attribute-Value)**: Storing attributes as rows instead of columns
❌ **God Tables**: Single table with hundreds of columns
❌ **Premature Optimization**: Denormalizing before measuring performance
❌ **Ignoring Indexes**: Not indexing foreign keys and frequently queried columns
❌ **Wrong Database Choice**: Using document DB for highly relational data

---

## Summary

- **Relational databases** excel at structured data with complex relationships and strong consistency requirements
- **NoSQL databases** provide flexibility and scalability for specific use cases
- **Normalization** reduces redundancy but may impact performance
- **Denormalization** improves read performance at the cost of data integrity
- **Polyglot persistence** uses multiple databases optimized for different workloads
- **Choose databases** based on access patterns, consistency needs, and scale requirements

---

## Further Reading

- "Designing Data-Intensive Applications" by Martin Kleppmann
- PostgreSQL Documentation: https://www.postgresql.org/docs/
- MongoDB University: https://university.mongodb.com/
- CAP Theorem Explained: https://www.ibm.com/topics/cap-theorem

---

**Next Topic**: [Data Storage & Access →](../02-data-storage-access/lesson.md)
