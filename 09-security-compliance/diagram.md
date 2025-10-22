# Security & Compliance - Diagrams

This file contains all visual diagrams for understanding database security and compliance.

---

## 1. Authentication Methods

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Authentication Flow"
        Client[Client Application]
        
        Method1[Password Authentication]
        Method2[Certificate Authentication]
        Method3[LDAP/AD Authentication]
        Method4[Multi-Factor Authentication]
        
        Client --> Method1
        Client --> Method2
        Client --> Method3
        Client --> Method4
        
        Method1 --> Verify1[Verify Password Hash]
        Method2 --> Verify2[Verify Certificate]
        Method3 --> Verify3[Query LDAP Server]
        Method4 --> Verify4[Verify Token + OTP]
        
        Verify1 --> Grant[Grant Access]
        Verify2 --> Grant
        Verify3 --> Grant
        Verify4 --> Grant
    end
    
    style Method4 fill:#2d5016
    style Grant fill:#2d5016
```

---

## 2. Role-Based Access Control (RBAC)

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "RBAC Hierarchy"
        Admin[Admin Role]
        ReadWrite[ReadWrite Role]
        ReadOnly[ReadOnly Role]
        
        Admin -->|Inherits| ReadWrite
        ReadWrite -->|Inherits| ReadOnly
        
        Admin_Perms[Permissions:<br/>ALL PRIVILEGES<br/>CREATE/DROP<br/>GRANT]
        
        RW_Perms[Permissions:<br/>SELECT<br/>INSERT<br/>UPDATE<br/>DELETE]
        
        RO_Perms[Permissions:<br/>SELECT]
        
        Admin -.-> Admin_Perms
        ReadWrite -.-> RW_Perms
        ReadOnly -.-> RO_Perms
        
        User1[Alice] --> Admin
        User2[Bob] --> ReadWrite
        User3[Carol] --> ReadOnly
    end
    
    style Admin fill:#5d1a3a
    style ReadWrite fill:#5d3a1a
    style ReadOnly fill:#2d5016
```

---

## 3. Encryption at Rest and in Transit

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Data Protection"
        App[Application]
        
        Transit[Encryption in Transit<br/>TLS/SSL]
        
        DB[Database Server]
        
        Rest[Encryption at Rest<br/>TDE/LUKS]
        
        Disk[(Encrypted Disk)]
        
        App -->|HTTPS/TLS| Transit
        Transit -->|Encrypted Connection| DB
        DB -->|Encrypted Write| Rest
        Rest -->|Encrypted Storage| Disk
        
        Keys[Key Management<br/>KMS/Vault]
        
        Rest -.->|Fetch Keys| Keys
    end
    
    style Transit fill:#2d5016
    style Rest fill:#1a3a5d
    style Keys fill:#5d3a1a
```

---

## 4. Row-Level Security (RLS)

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant User1 as User: Alice
    participant User2 as User: Bob
    participant DB as Database
    participant RLS as RLS Policy
    
    Note over User1,RLS: Alice queries documents
    
    User1->>DB: SELECT * FROM documents
    DB->>RLS: Check policy for Alice
    RLS-->>DB: Filter: user_id = 'alice'
    DB-->>User1: Return only Alice's documents
    
    Note over User2,RLS: Bob queries documents
    
    User2->>DB: SELECT * FROM documents
    DB->>RLS: Check policy for Bob
    RLS-->>DB: Filter: user_id = 'bob'
    DB-->>User2: Return only Bob's documents
    
    Note over User1,RLS: Same query, different results based on user
```

---

## 5. Audit Logging Architecture

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Audit System"
        App[Application]
        DB[(Database)]
        
        Trigger[Audit Triggers]
        Log[(Audit Log Table)]
        
        SIEM[SIEM System<br/>Splunk/ELK]
        
        Alert[Alert System]
        
        App -->|Query| DB
        DB -->|Fire Trigger| Trigger
        Trigger -->|Log Event| Log
        
        Log -.->|Stream| SIEM
        SIEM -.->|Anomaly Detection| Alert
        
        Events[Logged Events:<br/>- Login/Logout<br/>- SELECT/INSERT/UPDATE/DELETE<br/>- Schema changes<br/>- Permission changes<br/>- Failed access attempts]
    end
    
    style Trigger fill:#2d5016
    style Log fill:#1a3a5d
    style Alert fill:#5d1a3a
```

---

## 6. Data Masking Strategy

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Data Masking"
        Original[Original Data<br/>SSN: 123-45-6789<br/>Email: alice@example.com<br/>Card: 1234-5678-9012-3456]
        
        Static[Static Masking<br/>Test/Dev Environments]
        Dynamic[Dynamic Masking<br/>Production Queries]
        
        Original --> Static
        Original --> Dynamic
        
        Static_Result[Masked Data<br/>SSN: XXX-XX-6789<br/>Email: a***e@example.com<br/>Card: ****-****-****-3456]
        
        Dynamic_Result[Real-time Masking<br/>Based on User Role]
        
        Static --> Static_Result
        Dynamic --> Dynamic_Result
        
        Admin[Admin User] -.->|See All| Original
        Regular[Regular User] -.->|See Masked| Dynamic_Result
    end
    
    style Original fill:#5d1a3a
    style Static_Result fill:#2d5016
    style Dynamic_Result fill:#1a3a5d
```

---

## 7. GDPR Compliance Workflow

```mermaid
%%{init: {'theme':'dark'}}%%
flowchart TD
    Request[User Data Request] --> Type{Request Type?}
    
    Type -->|Access| Access[Right to Access<br/>Export all user data]
    Type -->|Rectify| Rectify[Right to Rectification<br/>Update incorrect data]
    Type -->|Erase| Erase[Right to Erasure<br/>Delete user data]
    Type -->|Port| Port[Right to Portability<br/>Transfer data]
    
    Access --> Collect[Collect all user data<br/>from all systems]
    Collect --> Format[Format as JSON/CSV]
    Format --> Deliver[Deliver to user]
    
    Rectify --> Update[Update user data]
    Update --> Notify[Notify affected systems]
    
    Erase --> Anonymize[Anonymize personal data]
    Anonymize --> Retain[Retain for legal period]
    Retain --> Delete[Permanent deletion]
    
    Port --> Export[Export in standard format]
    Export --> Transfer[Transfer to new provider]
    
    Deliver --> Log[Log compliance action]
    Notify --> Log
    Delete --> Log
    Transfer --> Log
    
    Log --> Audit[Audit trail for 7 years]
    
    style Erase fill:#5d1a3a
    style Log fill:#2d5016
    style Audit fill:#1a3a5d
```

---

## 8. Security Layers

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Defense in Depth"
        L1[Layer 1: Network Security<br/>Firewall, VPN, IP Whitelist]
        L2[Layer 2: Authentication<br/>Strong passwords, MFA]
        L3[Layer 3: Authorization<br/>RBAC, Least Privilege]
        L4[Layer 4: Encryption<br/>TLS, TDE, Column Encryption]
        L5[Layer 5: Audit & Monitoring<br/>Logging, Alerts, SIEM]
        L6[Layer 6: Data Masking<br/>Sensitive data protection]
        L7[Layer 7: Backup & Recovery<br/>Encrypted backups, DR]
        
        L1 --> L2
        L2 --> L3
        L3 --> L4
        L4 --> L5
        L5 --> L6
        L6 --> L7
        
        Attacker[Attacker] -.->|Blocked| L1
    end
    
    style L1 fill:#5d1a3a
    style L4 fill:#2d5016
    style L7 fill:#1a3a5d
```

---

## 9. SQL Injection Prevention

```mermaid
%%{init: {'theme':'dark'}}%%
sequenceDiagram
    participant User
    participant App
    participant DB
    
    Note over User,DB: Vulnerable Code (Bad)
    
    User->>App: Input: admin' OR '1'='1
    App->>DB: SELECT * FROM users WHERE username='admin' OR '1'='1'
    DB-->>App: All users returned! (SQL Injection)
    
    Note over User,DB: Secure Code (Good)
    
    User->>App: Input: admin' OR '1'='1
    App->>App: Use Prepared Statement
    App->>DB: SELECT * FROM users WHERE username=?<br/>Param: admin' OR '1'='1
    DB->>DB: Treat as literal string
    DB-->>App: No match found (Safe)
    
    Note over User,DB: Additional Protections
    App->>App: Input validation
    App->>App: Least privilege principle
    App->>DB: Limited permissions
```

---

## 10. Compliance Requirements Matrix

```mermaid
%%{init: {'theme':'dark'}}%%
graph TD
    subgraph "Compliance Standards"
        GDPR[GDPR<br/>EU Data Protection]
        HIPAA[HIPAA<br/>Healthcare Data]
        PCI[PCI-DSS<br/>Payment Card Data]
        SOC2[SOC 2<br/>Service Organization]
        
        GDPR --> GDPR_Req[Requirements:<br/>- Consent management<br/>- Right to erasure<br/>- Data portability<br/>- Breach notification]
        
        HIPAA --> HIPAA_Req[Requirements:<br/>- PHI encryption<br/>- Access controls<br/>- Audit logs<br/>- BAA agreements]
        
        PCI --> PCI_Req[Requirements:<br/>- Cardholder data encryption<br/>- Network segmentation<br/>- Vulnerability management<br/>- Access restrictions]
        
        SOC2 --> SOC2_Req[Requirements:<br/>- Security controls<br/>- Availability monitoring<br/>- Confidentiality<br/>- Privacy measures]
    end
    
    style GDPR fill:#2d5016
    style HIPAA fill:#1a3a5d
    style PCI fill:#5d3a1a
    style SOC2 fill:#3a5d1a
```

---

## Summary

These diagrams illustrate:
1. **Authentication methods** for database access
2. **RBAC hierarchy** for permission management
3. **Encryption** at rest and in transit
4. **Row-level security** for fine-grained access
5. **Audit logging** architecture
6. **Data masking** strategies
7. **GDPR compliance** workflow
8. **Security layers** (defense in depth)
9. **SQL injection** prevention
10. **Compliance requirements** matrix

Use these diagrams to understand database security and compliance strategies.

---

**Related**: [Lesson Content](lesson.md) | [Code Examples](examples/)
