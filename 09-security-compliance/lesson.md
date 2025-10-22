# Security & Compliance

## Introduction

Database security protects sensitive data from unauthorized access, breaches, and compliance violations. With regulations like GDPR, HIPAA, and PCI-DSS, security is both a technical and legal requirement.

**Real-World Relevance**: Equifax breach (2017) exposed 147 million records due to unpatched vulnerabilities. Proper security prevents catastrophic breaches and regulatory fines.

---

## 🟢 Basic Level

### Authentication

**Methods**:

**1. Password Authentication**:
```sql
CREATE USER app_user WITH PASSWORD 'secure_password';
```

**2. Certificate Authentication**:
```sql
-- pg_hba.conf
hostssl all all 0.0.0.0/0 cert clientcert=1
```

**3. LDAP/Active Directory**:
```sql
-- pg_hba.conf
host all all 0.0.0.0/0 ldap ldapserver=ldap.company.com
```

### Authorization (RBAC)

**Role-Based Access Control**:
```sql
-- Create roles
CREATE ROLE readonly;
CREATE ROLE readwrite;
CREATE ROLE admin;

-- Grant permissions
GRANT SELECT ON ALL TABLES IN SCHEMA public TO readonly;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO readwrite;
GRANT ALL PRIVILEGES ON DATABASE mydb TO admin;

-- Assign roles to users
GRANT readonly TO app_user;
```

### Encryption

**At Rest**:
- Full disk encryption (LUKS, BitLocker)
- Transparent Data Encryption (TDE)
- Column-level encryption

**In Transit**:
```sql
-- Require SSL
ALTER SYSTEM SET ssl = on;

-- pg_hba.conf
hostssl all all 0.0.0.0/0 md5
```

---

## 🟡 Intermediate Level

### Row-Level Security (RLS)

**Example**:
```sql
-- Enable RLS
ALTER TABLE documents ENABLE ROW LEVEL SECURITY;

-- Create policy
CREATE POLICY user_documents ON documents
    FOR ALL
    TO app_user
    USING (user_id = current_user_id());

-- Users only see their own documents
SELECT * FROM documents; -- Filtered automatically
```

### Audit Logging

**Setup**:
```sql
-- Enable logging
ALTER SYSTEM SET log_statement = 'all';
ALTER SYSTEM SET log_connections = on;
ALTER SYSTEM SET log_disconnections = on;

-- Create audit table
CREATE TABLE audit_log (
    log_id SERIAL PRIMARY KEY,
    user_name TEXT,
    action TEXT,
    table_name TEXT,
    timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Audit trigger
CREATE OR REPLACE FUNCTION audit_trigger()
RETURNS TRIGGER AS $$
BEGIN
    INSERT INTO audit_log (user_name, action, table_name)
    VALUES (current_user, TG_OP, TG_TABLE_NAME);
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER users_audit
AFTER INSERT OR UPDATE OR DELETE ON users
FOR EACH ROW EXECUTE FUNCTION audit_trigger();
```

---

## 🔴 Advanced Level

### Data Masking

**Dynamic Data Masking**:
```sql
CREATE OR REPLACE FUNCTION mask_email(email TEXT)
RETURNS TEXT AS $$
BEGIN
    RETURN regexp_replace(email, '(.{2}).*(@.*)', '\1***\2');
END;
$$ LANGUAGE plpgsql;

-- Usage
SELECT mask_email(email) FROM users;
-- alice@example.com → al***@example.com
```

### Compliance (GDPR)

**Right to be Forgotten**:
```sql
-- Anonymize user data
UPDATE users 
SET email = 'deleted_' || user_id || '@deleted.com',
    name = 'Deleted User',
    phone = NULL
WHERE user_id = 12345;
```

**Data Retention**:
```sql
-- Delete old data
DELETE FROM logs WHERE created_at < NOW() - INTERVAL '90 days';
```

---

## Best Practices

1. **Principle of Least Privilege**
2. **Encrypt sensitive data**
3. **Regular security audits**
4. **Monitor access logs**
5. **Patch vulnerabilities promptly**
6. **Backup encryption keys**

---

## Summary

- **Authentication** verifies identity
- **Authorization** controls access
- **Encryption** protects data at rest and in transit
- **RLS** provides fine-grained access control
- **Audit logging** tracks all database activity
- **Compliance** requires data protection and retention policies

---

**Previous**: [← Backup](../08-backup-recovery-integrity/lesson.md) | **Next**: [Operations →](../10-operations-tooling/lesson.md)
