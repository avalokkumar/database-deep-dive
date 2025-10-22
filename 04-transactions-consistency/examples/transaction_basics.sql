-- ============================================
-- Transaction Basics
-- Comprehensive transaction examples
-- ============================================

-- Create sample tables
DROP TABLE IF EXISTS accounts CASCADE;
DROP TABLE IF EXISTS transactions CASCADE;
DROP TABLE IF EXISTS audit_log CASCADE;

CREATE TABLE accounts (
    account_id SERIAL PRIMARY KEY,
    account_number VARCHAR(20) UNIQUE NOT NULL,
    customer_name VARCHAR(255) NOT NULL,
    balance DECIMAL(12, 2) NOT NULL DEFAULT 0,
    account_type VARCHAR(50) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT positive_balance CHECK (balance >= 0)
);

CREATE TABLE transactions (
    transaction_id SERIAL PRIMARY KEY,
    from_account_id INTEGER REFERENCES accounts(account_id),
    to_account_id INTEGER REFERENCES accounts(account_id),
    amount DECIMAL(12, 2) NOT NULL,
    transaction_type VARCHAR(50) NOT NULL,
    status VARCHAR(20) DEFAULT 'pending',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT positive_amount CHECK (amount > 0)
);

CREATE TABLE audit_log (
    log_id SERIAL PRIMARY KEY,
    transaction_id INTEGER,
    action VARCHAR(100),
    details TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Insert sample accounts
INSERT INTO accounts (account_number, customer_name, balance, account_type) VALUES
    ('ACC001', 'Alice Johnson', 5000.00, 'checking'),
    ('ACC002', 'Bob Smith', 3000.00, 'checking'),
    ('ACC003', 'Carol Williams', 10000.00, 'savings'),
    ('ACC004', 'Dave Brown', 2000.00, 'checking');

-- ============================================
-- SCENARIO 1: Basic Transaction (COMMIT)
-- ============================================

BEGIN;

-- Transfer $500 from Alice to Bob
UPDATE accounts SET balance = balance - 500 WHERE account_number = 'ACC001';
UPDATE accounts SET balance = balance + 500 WHERE account_number = 'ACC002';

-- Record transaction
INSERT INTO transactions (from_account_id, to_account_id, amount, transaction_type, status)
VALUES (1, 2, 500.00, 'transfer', 'completed');

-- Verify balances
SELECT account_number, customer_name, balance 
FROM accounts 
WHERE account_number IN ('ACC001', 'ACC002');

COMMIT;

-- ============================================
-- SCENARIO 2: Transaction Rollback
-- ============================================

BEGIN;

-- Attempt to transfer more than available balance
UPDATE accounts SET balance = balance - 10000 WHERE account_number = 'ACC001';
-- This would violate CHECK constraint

-- Rollback the transaction
ROLLBACK;

-- Verify balance unchanged
SELECT account_number, balance FROM accounts WHERE account_number = 'ACC001';

-- ============================================
-- SCENARIO 3: Savepoints
-- ============================================

BEGIN;

-- First operation
UPDATE accounts SET balance = balance - 100 WHERE account_number = 'ACC001';
SAVEPOINT after_debit;

-- Second operation
UPDATE accounts SET balance = balance + 100 WHERE account_number = 'ACC002';
SAVEPOINT after_credit;

-- Third operation (intentional error)
UPDATE accounts SET balance = balance - 5000 WHERE account_number = 'ACC001';
-- This fails due to constraint

-- Rollback to savepoint
ROLLBACK TO SAVEPOINT after_credit;

-- Complete the transaction
COMMIT;

-- ============================================
-- SCENARIO 4: Atomicity Demonstration
-- ============================================

-- Successful atomic transaction
BEGIN;

UPDATE accounts SET balance = balance - 200 WHERE account_id = 1;
UPDATE accounts SET balance = balance + 200 WHERE account_id = 2;

INSERT INTO transactions (from_account_id, to_account_id, amount, transaction_type, status)
VALUES (1, 2, 200.00, 'transfer', 'completed');

INSERT INTO audit_log (transaction_id, action, details)
VALUES (currval('transactions_transaction_id_seq'), 'TRANSFER', 'Transfer completed successfully');

COMMIT;

-- Failed atomic transaction (all or nothing)
BEGIN;

UPDATE accounts SET balance = balance - 300 WHERE account_id = 1;
UPDATE accounts SET balance = balance + 300 WHERE account_id = 2;

-- Simulate error
DO $$
BEGIN
    IF (SELECT balance FROM accounts WHERE account_id = 1) < 0 THEN
        RAISE EXCEPTION 'Insufficient funds';
    END IF;
END $$;

-- This won't execute due to exception
COMMIT;

-- Verify no changes were made
SELECT account_number, balance FROM accounts WHERE account_id IN (1, 2);

-- ============================================
-- SCENARIO 5: Consistency with Constraints
-- ============================================

BEGIN;

-- Try to violate CHECK constraint
UPDATE accounts SET balance = -100 WHERE account_id = 1;
-- ERROR: new row violates check constraint "positive_balance"

ROLLBACK;

-- Try to violate UNIQUE constraint
BEGIN;
INSERT INTO accounts (account_number, customer_name, balance, account_type)
VALUES ('ACC001', 'Duplicate Account', 1000.00, 'checking');
-- ERROR: duplicate key value violates unique constraint
ROLLBACK;

-- Try to violate FOREIGN KEY constraint
BEGIN;
INSERT INTO transactions (from_account_id, to_account_id, amount, transaction_type)
VALUES (999, 1, 100.00, 'transfer');
-- ERROR: insert or update violates foreign key constraint
ROLLBACK;

-- ============================================
-- SCENARIO 6: Multi-Statement Transaction
-- ============================================

BEGIN;

-- Complex business logic in single transaction
DO $$
DECLARE
    v_from_account INTEGER := 1;
    v_to_account INTEGER := 2;
    v_amount DECIMAL(12, 2) := 750.00;
    v_from_balance DECIMAL(12, 2);
    v_transaction_id INTEGER;
BEGIN
    -- Check source balance
    SELECT balance INTO v_from_balance 
    FROM accounts 
    WHERE account_id = v_from_account 
    FOR UPDATE;
    
    IF v_from_balance < v_amount THEN
        RAISE EXCEPTION 'Insufficient funds: % < %', v_from_balance, v_amount;
    END IF;
    
    -- Perform transfer
    UPDATE accounts 
    SET balance = balance - v_amount,
        updated_at = CURRENT_TIMESTAMP
    WHERE account_id = v_from_account;
    
    UPDATE accounts 
    SET balance = balance + v_amount,
        updated_at = CURRENT_TIMESTAMP
    WHERE account_id = v_to_account;
    
    -- Record transaction
    INSERT INTO transactions (from_account_id, to_account_id, amount, transaction_type, status)
    VALUES (v_from_account, v_to_account, v_amount, 'transfer', 'completed')
    RETURNING transaction_id INTO v_transaction_id;
    
    -- Audit log
    INSERT INTO audit_log (transaction_id, action, details)
    VALUES (v_transaction_id, 'TRANSFER', 
            format('Transferred %s from account %s to account %s', 
                   v_amount, v_from_account, v_to_account));
    
    RAISE NOTICE 'Transfer completed: Transaction ID %', v_transaction_id;
END $$;

COMMIT;

-- ============================================
-- SCENARIO 7: Transaction with Error Handling
-- ============================================

CREATE OR REPLACE FUNCTION transfer_funds(
    p_from_account INTEGER,
    p_to_account INTEGER,
    p_amount DECIMAL(12, 2)
) RETURNS INTEGER AS $$
DECLARE
    v_transaction_id INTEGER;
    v_from_balance DECIMAL(12, 2);
BEGIN
    -- Start transaction (implicit in function)
    
    -- Lock and check source account
    SELECT balance INTO v_from_balance
    FROM accounts
    WHERE account_id = p_from_account
    FOR UPDATE;
    
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Source account % not found', p_from_account;
    END IF;
    
    IF v_from_balance < p_amount THEN
        RAISE EXCEPTION 'Insufficient funds: balance=%, amount=%', v_from_balance, p_amount;
    END IF;
    
    -- Check destination account exists
    PERFORM 1 FROM accounts WHERE account_id = p_to_account FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Destination account % not found', p_to_account;
    END IF;
    
    -- Perform transfer
    UPDATE accounts SET balance = balance - p_amount WHERE account_id = p_from_account;
    UPDATE accounts SET balance = balance + p_amount WHERE account_id = p_to_account;
    
    -- Record transaction
    INSERT INTO transactions (from_account_id, to_account_id, amount, transaction_type, status)
    VALUES (p_from_account, p_to_account, p_amount, 'transfer', 'completed')
    RETURNING transaction_id INTO v_transaction_id;
    
    -- Audit
    INSERT INTO audit_log (transaction_id, action, details)
    VALUES (v_transaction_id, 'TRANSFER', 
            format('Transfer of %s from %s to %s', p_amount, p_from_account, p_to_account));
    
    RETURN v_transaction_id;
    
EXCEPTION
    WHEN OTHERS THEN
        -- Log error
        INSERT INTO audit_log (action, details)
        VALUES ('TRANSFER_FAILED', SQLERRM);
        
        RAISE;
END;
$$ LANGUAGE plpgsql;

-- Test the function
SELECT transfer_funds(1, 2, 100.00);

-- Test with insufficient funds
-- SELECT transfer_funds(1, 2, 100000.00);  -- Will fail

-- ============================================
-- SCENARIO 8: Batch Operations in Transaction
-- ============================================

BEGIN;

-- Process multiple transfers atomically
INSERT INTO transactions (from_account_id, to_account_id, amount, transaction_type, status)
VALUES 
    (1, 2, 50.00, 'transfer', 'pending'),
    (2, 3, 75.00, 'transfer', 'pending'),
    (3, 4, 100.00, 'transfer', 'pending');

-- Apply all transfers
UPDATE accounts a
SET balance = balance - t.amount
FROM transactions t
WHERE a.account_id = t.from_account_id
  AND t.status = 'pending';

UPDATE accounts a
SET balance = balance + t.amount
FROM transactions t
WHERE a.account_id = t.to_account_id
  AND t.status = 'pending';

-- Mark as completed
UPDATE transactions SET status = 'completed' WHERE status = 'pending';

COMMIT;

-- ============================================
-- SCENARIO 9: Transaction Timeout
-- ============================================

-- Set statement timeout
SET statement_timeout = '5s';

BEGIN;

-- Long-running query
SELECT pg_sleep(10);  -- Will timeout after 5 seconds

COMMIT;

-- Reset timeout
RESET statement_timeout;

-- ============================================
-- SCENARIO 10: Read-Only Transaction
-- ============================================

BEGIN TRANSACTION READ ONLY;

-- Can read data
SELECT * FROM accounts;

-- Cannot modify data
-- UPDATE accounts SET balance = 1000 WHERE account_id = 1;
-- ERROR: cannot execute UPDATE in a read-only transaction

COMMIT;

-- ============================================
-- SCENARIO 11: Deferred Constraints
-- ============================================

-- Create table with deferrable constraint
CREATE TABLE parent_child (
    parent_id INTEGER PRIMARY KEY,
    child_id INTEGER,
    CONSTRAINT fk_child FOREIGN KEY (child_id) 
        REFERENCES parent_child(parent_id) 
        DEFERRABLE INITIALLY DEFERRED
);

BEGIN;

-- Insert parent and child in any order
INSERT INTO parent_child VALUES (2, 1);  -- Child references 1
INSERT INTO parent_child VALUES (1, NULL);  -- Parent 1

-- Constraint checked at COMMIT
COMMIT;

-- ============================================
-- SCENARIO 12: Transaction Monitoring
-- ============================================

-- View current transactions
SELECT 
    pid,
    usename,
    application_name,
    state,
    query_start,
    state_change,
    query
FROM pg_stat_activity
WHERE state != 'idle'
ORDER BY query_start;

-- View locks held by transactions
SELECT 
    l.locktype,
    l.relation::regclass,
    l.mode,
    l.granted,
    a.usename,
    a.query
FROM pg_locks l
JOIN pg_stat_activity a ON l.pid = a.pid
WHERE l.granted = true;

-- ============================================
-- PERFORMANCE COMPARISON
-- ============================================

-- Without transaction (autocommit)
\timing on
UPDATE accounts SET balance = balance + 1 WHERE account_id = 1;
UPDATE accounts SET balance = balance + 1 WHERE account_id = 2;
UPDATE accounts SET balance = balance + 1 WHERE account_id = 3;
\timing off

-- With transaction (batched)
\timing on
BEGIN;
UPDATE accounts SET balance = balance + 1 WHERE account_id = 1;
UPDATE accounts SET balance = balance + 1 WHERE account_id = 2;
UPDATE accounts SET balance = balance + 1 WHERE account_id = 3;
COMMIT;
\timing off

-- ============================================
-- CLEANUP
-- ============================================

-- DROP TABLE IF EXISTS audit_log CASCADE;
-- DROP TABLE IF EXISTS transactions CASCADE;
-- DROP TABLE IF EXISTS accounts CASCADE;
-- DROP FUNCTION IF EXISTS transfer_funds;
