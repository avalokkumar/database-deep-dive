-- ============================================
-- Transaction Isolation Levels
-- Demonstrating different isolation behaviors
-- ============================================

-- Setup tables
DROP TABLE IF EXISTS inventory CASCADE;
DROP TABLE IF EXISTS orders CASCADE;

CREATE TABLE inventory (
    product_id SERIAL PRIMARY KEY,
    product_name VARCHAR(255) NOT NULL,
    quantity INTEGER NOT NULL DEFAULT 0,
    reserved INTEGER NOT NULL DEFAULT 0,
    version INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE orders (
    order_id SERIAL PRIMARY KEY,
    product_id INTEGER REFERENCES inventory(product_id),
    quantity INTEGER NOT NULL,
    status VARCHAR(50) DEFAULT 'pending',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Insert sample data
INSERT INTO inventory (product_name, quantity) VALUES
    ('Laptop', 100),
    ('Mouse', 500),
    ('Keyboard', 300);

-- ============================================
-- ISOLATION LEVEL 1: READ UNCOMMITTED
-- ============================================

-- PostgreSQL doesn't support true READ UNCOMMITTED
-- It treats it as READ COMMITTED

-- Session 1:
BEGIN TRANSACTION ISOLATION LEVEL READ UNCOMMITTED;
UPDATE inventory SET quantity = 50 WHERE product_id = 1;
-- Don't commit yet

-- Session 2:
BEGIN TRANSACTION ISOLATION LEVEL READ UNCOMMITTED;
SELECT quantity FROM inventory WHERE product_id = 1;
-- In PostgreSQL: sees 100 (committed value)
-- In MySQL READ UNCOMMITTED: would see 50 (dirty read)
COMMIT;

-- Session 1:
ROLLBACK;

-- ============================================
-- ISOLATION LEVEL 2: READ COMMITTED (Default)
-- ============================================

-- Demonstrates Non-Repeatable Reads

-- Session 1:
BEGIN TRANSACTION ISOLATION LEVEL READ COMMITTED;

SELECT quantity FROM inventory WHERE product_id = 1;
-- Result: 100

-- Wait for Session 2 to update...

-- Session 2:
BEGIN;
UPDATE inventory SET quantity = 75 WHERE product_id = 1;
COMMIT;

-- Session 1 (continued):
SELECT quantity FROM inventory WHERE product_id = 1;
-- Result: 75 (changed! Non-repeatable read)

COMMIT;

-- ============================================
-- SCENARIO: Lost Update Problem
-- ============================================

-- Reset data
UPDATE inventory SET quantity = 100 WHERE product_id = 1;

-- Session 1:
BEGIN TRANSACTION ISOLATION LEVEL READ COMMITTED;
SELECT quantity FROM inventory WHERE product_id = 1;  -- 100
-- Calculate new quantity: 100 - 10 = 90

-- Session 2:
BEGIN TRANSACTION ISOLATION LEVEL READ COMMITTED;
SELECT quantity FROM inventory WHERE product_id = 1;  -- 100
-- Calculate new quantity: 100 - 20 = 80

-- Session 1 (continued):
UPDATE inventory SET quantity = 90 WHERE product_id = 1;
COMMIT;

-- Session 2 (continued):
UPDATE inventory SET quantity = 80 WHERE product_id = 1;
COMMIT;

-- Result: quantity = 80 (lost Session 1's update!)
SELECT quantity FROM inventory WHERE product_id = 1;

-- ============================================
-- ISOLATION LEVEL 3: REPEATABLE READ
-- ============================================

-- Reset data
UPDATE inventory SET quantity = 100 WHERE product_id = 1;

-- Session 1:
BEGIN TRANSACTION ISOLATION LEVEL REPEATABLE READ;

SELECT quantity FROM inventory WHERE product_id = 1;
-- Result: 100

-- Session 2:
BEGIN;
UPDATE inventory SET quantity = 75 WHERE product_id = 1;
COMMIT;

-- Session 1 (continued):
SELECT quantity FROM inventory WHERE product_id = 1;
-- Result: Still 100 (snapshot isolation)

-- Try to update
UPDATE inventory SET quantity = 90 WHERE product_id = 1;
-- ERROR: could not serialize access due to concurrent update

ROLLBACK;

-- ============================================
-- SCENARIO: Phantom Reads
-- ============================================

-- Session 1:
BEGIN TRANSACTION ISOLATION LEVEL REPEATABLE READ;

SELECT COUNT(*) FROM inventory WHERE quantity > 50;
-- Result: 3 products

-- Session 2:
BEGIN;
INSERT INTO inventory (product_name, quantity) VALUES ('Monitor', 75);
COMMIT;

-- Session 1 (continued):
SELECT COUNT(*) FROM inventory WHERE quantity > 50;
-- In REPEATABLE READ: Still 3 (no phantom in PostgreSQL)
-- In some databases: 4 (phantom read)

COMMIT;

-- ============================================
-- ISOLATION LEVEL 4: SERIALIZABLE
-- ============================================

-- Reset data
DELETE FROM inventory WHERE product_id > 3;
UPDATE inventory SET quantity = 100;

-- Session 1:
BEGIN TRANSACTION ISOLATION LEVEL SERIALIZABLE;

SELECT SUM(quantity) FROM inventory;
-- Result: 300

-- Session 2:
BEGIN TRANSACTION ISOLATION LEVEL SERIALIZABLE;

INSERT INTO inventory (product_name, quantity) VALUES ('Webcam', 50);

-- Try to commit
COMMIT;
-- May succeed or fail depending on timing

-- Session 1 (continued):
SELECT SUM(quantity) FROM inventory;
-- Result: Still 300 (serializable snapshot)

COMMIT;
-- May fail with serialization error if conflict detected

-- ============================================
-- SCENARIO: Write Skew Prevention
-- ============================================

-- Setup: On-call doctors table
DROP TABLE IF EXISTS on_call_doctors CASCADE;

CREATE TABLE on_call_doctors (
    doctor_id SERIAL PRIMARY KEY,
    doctor_name VARCHAR(255) NOT NULL,
    on_duty BOOLEAN NOT NULL DEFAULT true
);

INSERT INTO on_call_doctors (doctor_name, on_duty) VALUES
    ('Dr. Alice', true),
    ('Dr. Bob', true);

-- Business rule: At least one doctor must be on duty

-- Session 1 (Dr. Alice going off duty):
BEGIN TRANSACTION ISOLATION LEVEL REPEATABLE READ;

SELECT COUNT(*) FROM on_call_doctors WHERE on_duty = true;
-- Result: 2 (safe to go off duty)

-- Session 2 (Dr. Bob going off duty):
BEGIN TRANSACTION ISOLATION LEVEL REPEATABLE READ;

SELECT COUNT(*) FROM on_call_doctors WHERE on_duty = true;
-- Result: 2 (safe to go off duty)

-- Session 1 (continued):
UPDATE on_call_doctors SET on_duty = false WHERE doctor_name = 'Dr. Alice';
COMMIT;

-- Session 2 (continued):
UPDATE on_call_doctors SET on_duty = false WHERE doctor_name = 'Dr. Bob';
COMMIT;

-- Result: 0 doctors on duty! (Write skew)
SELECT COUNT(*) FROM on_call_doctors WHERE on_duty = true;

-- Solution: Use SERIALIZABLE
-- Reset
UPDATE on_call_doctors SET on_duty = true;

-- Session 1:
BEGIN TRANSACTION ISOLATION LEVEL SERIALIZABLE;
SELECT COUNT(*) FROM on_call_doctors WHERE on_duty = true;
UPDATE on_call_doctors SET on_duty = false WHERE doctor_name = 'Dr. Alice';
COMMIT;

-- Session 2:
BEGIN TRANSACTION ISOLATION LEVEL SERIALIZABLE;
SELECT COUNT(*) FROM on_call_doctors WHERE on_duty = true;
UPDATE on_call_doctors SET on_duty = false WHERE doctor_name = 'Dr. Bob';
COMMIT;
-- ERROR: could not serialize access (prevented write skew!)

-- ============================================
-- SCENARIO: SELECT FOR UPDATE
-- ============================================

-- Reset inventory
UPDATE inventory SET quantity = 100 WHERE product_id = 1;

-- Session 1:
BEGIN;
SELECT quantity FROM inventory WHERE product_id = 1 FOR UPDATE;
-- Locks the row

-- Session 2:
BEGIN;
SELECT quantity FROM inventory WHERE product_id = 1 FOR UPDATE;
-- Waits for Session 1's lock

-- Session 1 (continued):
UPDATE inventory SET quantity = 90 WHERE product_id = 1;
COMMIT;

-- Session 2 (continued):
-- Now gets the lock and sees quantity = 90
UPDATE inventory SET quantity = 80 WHERE product_id = 1;
COMMIT;

-- ============================================
-- SCENARIO: Optimistic Locking with Version
-- ============================================

-- Reset
UPDATE inventory SET quantity = 100, version = 1 WHERE product_id = 1;

-- Session 1:
BEGIN;
SELECT quantity, version FROM inventory WHERE product_id = 1;
-- quantity=100, version=1

-- Session 2:
BEGIN;
SELECT quantity, version FROM inventory WHERE product_id = 1;
-- quantity=100, version=1

-- Session 1 (continued):
UPDATE inventory 
SET quantity = 90, version = version + 1
WHERE product_id = 1 AND version = 1;
-- 1 row updated
COMMIT;

-- Session 2 (continued):
UPDATE inventory 
SET quantity = 80, version = version + 1
WHERE product_id = 1 AND version = 1;
-- 0 rows updated (version changed!)

-- Check and retry
SELECT quantity, version FROM inventory WHERE product_id = 1;
-- quantity=90, version=2

UPDATE inventory 
SET quantity = 80, version = version + 1
WHERE product_id = 1 AND version = 2;
-- 1 row updated

COMMIT;

-- ============================================
-- COMPARISON TABLE
-- ============================================

CREATE TEMP TABLE isolation_comparison AS
SELECT 
    'Read Uncommitted' AS isolation_level,
    'No' AS prevents_dirty_read,
    'No' AS prevents_nonrepeatable_read,
    'No' AS prevents_phantom_read,
    'Lowest' AS concurrency,
    'Highest' AS performance
UNION ALL
SELECT 
    'Read Committed',
    'Yes',
    'No',
    'No',
    'High',
    'High'
UNION ALL
SELECT 
    'Repeatable Read',
    'Yes',
    'Yes',
    'Partial',
    'Medium',
    'Medium'
UNION ALL
SELECT 
    'Serializable',
    'Yes',
    'Yes',
    'Yes',
    'Lowest',
    'Lowest';

SELECT * FROM isolation_comparison;

-- ============================================
-- PRACTICAL EXAMPLES
-- ============================================

-- E-commerce: Reserve inventory
CREATE OR REPLACE FUNCTION reserve_inventory(
    p_product_id INTEGER,
    p_quantity INTEGER
) RETURNS BOOLEAN AS $$
DECLARE
    v_available INTEGER;
BEGIN
    -- Use REPEATABLE READ to prevent lost updates
    SET TRANSACTION ISOLATION LEVEL REPEATABLE READ;
    
    -- Lock and check availability
    SELECT quantity - reserved INTO v_available
    FROM inventory
    WHERE product_id = p_product_id
    FOR UPDATE;
    
    IF v_available < p_quantity THEN
        RETURN false;
    END IF;
    
    -- Reserve inventory
    UPDATE inventory
    SET reserved = reserved + p_quantity
    WHERE product_id = p_product_id;
    
    RETURN true;
    
EXCEPTION
    WHEN serialization_failure THEN
        -- Retry logic would go here
        RETURN false;
END;
$$ LANGUAGE plpgsql;

-- Test reservation
BEGIN;
SELECT reserve_inventory(1, 10);
COMMIT;

-- ============================================
-- MONITORING ISOLATION LEVELS
-- ============================================

-- Check current isolation level
SHOW transaction_isolation;

-- Check isolation level of active transactions
SELECT 
    pid,
    usename,
    application_name,
    state,
    query,
    xact_start
FROM pg_stat_activity
WHERE state = 'active'
  AND query NOT LIKE '%pg_stat_activity%';

-- ============================================
-- BEST PRACTICES
-- ============================================

/*
1. READ COMMITTED (Default):
   - Use for most applications
   - Good balance of consistency and performance
   - Prevents dirty reads
   
2. REPEATABLE READ:
   - Use for reports and analytics
   - Prevents non-repeatable reads
   - Snapshot isolation
   
3. SERIALIZABLE:
   - Use for critical financial transactions
   - Prevents all anomalies including write skew
   - Lowest concurrency, may need retry logic
   
4. Locking Strategies:
   - Use SELECT FOR UPDATE for pessimistic locking
   - Use version columns for optimistic locking
   - Keep transactions short
   - Acquire locks in consistent order
*/

-- ============================================
-- CLEANUP
-- ============================================

-- DROP TABLE IF EXISTS on_call_doctors CASCADE;
-- DROP TABLE IF EXISTS orders CASCADE;
-- DROP TABLE IF EXISTS inventory CASCADE;
-- DROP FUNCTION IF EXISTS reserve_inventory;
