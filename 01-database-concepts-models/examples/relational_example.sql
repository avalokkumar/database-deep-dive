-- ============================================
-- Relational Database Example
-- E-commerce System Schema
-- ============================================

-- Drop tables if they exist (for clean re-runs)
DROP TABLE IF EXISTS order_items CASCADE;
DROP TABLE IF EXISTS orders CASCADE;
DROP TABLE IF EXISTS products CASCADE;
DROP TABLE IF EXISTS categories CASCADE;
DROP TABLE IF EXISTS customers CASCADE;

-- ============================================
-- 1. CUSTOMERS TABLE
-- ============================================
CREATE TABLE customers (
    customer_id SERIAL PRIMARY KEY,
    email VARCHAR(255) UNIQUE NOT NULL,
    name VARCHAR(255) NOT NULL,
    phone VARCHAR(20),
    address TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Index for faster email lookups
CREATE INDEX idx_customers_email ON customers(email);

-- ============================================
-- 2. CATEGORIES TABLE
-- ============================================
CREATE TABLE categories (
    category_id SERIAL PRIMARY KEY,
    name VARCHAR(100) UNIQUE NOT NULL,
    description TEXT,
    parent_category_id INTEGER REFERENCES categories(category_id),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Index for hierarchical queries
CREATE INDEX idx_categories_parent ON categories(parent_category_id);

-- ============================================
-- 3. PRODUCTS TABLE
-- ============================================
CREATE TABLE products (
    product_id SERIAL PRIMARY KEY,
    category_id INTEGER NOT NULL REFERENCES categories(category_id),
    name VARCHAR(255) NOT NULL,
    description TEXT,
    price DECIMAL(10, 2) NOT NULL CHECK (price >= 0),
    stock_quantity INTEGER DEFAULT 0 CHECK (stock_quantity >= 0),
    is_active BOOLEAN DEFAULT true,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Indexes for common queries
CREATE INDEX idx_products_category ON products(category_id);
CREATE INDEX idx_products_price ON products(price);
CREATE INDEX idx_products_active ON products(is_active) WHERE is_active = true;

-- ============================================
-- 4. ORDERS TABLE
-- ============================================
CREATE TABLE orders (
    order_id SERIAL PRIMARY KEY,
    customer_id INTEGER NOT NULL REFERENCES customers(customer_id),
    order_date TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    total_amount DECIMAL(10, 2) NOT NULL CHECK (total_amount >= 0),
    status VARCHAR(50) DEFAULT 'pending' CHECK (status IN ('pending', 'processing', 'shipped', 'delivered', 'cancelled')),
    shipping_address TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Indexes for common queries
CREATE INDEX idx_orders_customer ON orders(customer_id);
CREATE INDEX idx_orders_date ON orders(order_date);
CREATE INDEX idx_orders_status ON orders(status);

-- ============================================
-- 5. ORDER_ITEMS TABLE (Many-to-Many)
-- ============================================
CREATE TABLE order_items (
    order_item_id SERIAL PRIMARY KEY,
    order_id INTEGER NOT NULL REFERENCES orders(order_id) ON DELETE CASCADE,
    product_id INTEGER NOT NULL REFERENCES products(product_id),
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    unit_price DECIMAL(10, 2) NOT NULL CHECK (unit_price >= 0),
    subtotal DECIMAL(10, 2) GENERATED ALWAYS AS (quantity * unit_price) STORED,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Indexes for joins
CREATE INDEX idx_order_items_order ON order_items(order_id);
CREATE INDEX idx_order_items_product ON order_items(product_id);

-- ============================================
-- SAMPLE DATA
-- ============================================

-- Insert customers
INSERT INTO customers (email, name, phone, address) VALUES
    ('alice@example.com', 'Alice Johnson', '555-0101', '123 Main St, City, State 12345'),
    ('bob@example.com', 'Bob Smith', '555-0102', '456 Oak Ave, City, State 12345'),
    ('carol@example.com', 'Carol Williams', '555-0103', '789 Pine Rd, City, State 12345');

-- Insert categories
INSERT INTO categories (name, description, parent_category_id) VALUES
    ('Electronics', 'Electronic devices and accessories', NULL),
    ('Computers', 'Desktop and laptop computers', 1),
    ('Accessories', 'Computer accessories', 2),
    ('Clothing', 'Apparel and fashion', NULL),
    ('Men', 'Men''s clothing', 4);

-- Insert products
INSERT INTO products (category_id, name, description, price, stock_quantity) VALUES
    (2, 'Dell Laptop', '15-inch laptop with 16GB RAM', 999.99, 50),
    (2, 'MacBook Pro', '13-inch laptop with M2 chip', 1299.99, 30),
    (3, 'Wireless Mouse', 'Ergonomic wireless mouse', 29.99, 200),
    (3, 'Mechanical Keyboard', 'RGB mechanical keyboard', 89.99, 100),
    (5, 'Cotton T-Shirt', 'Comfortable cotton t-shirt', 19.99, 500);

-- Insert orders
INSERT INTO orders (customer_id, total_amount, status, shipping_address) VALUES
    (1, 1029.98, 'delivered', '123 Main St, City, State 12345'),
    (2, 109.98, 'shipped', '456 Oak Ave, City, State 12345'),
    (3, 1299.99, 'processing', '789 Pine Rd, City, State 12345');

-- Insert order items
INSERT INTO order_items (order_id, product_id, quantity, unit_price) VALUES
    (1, 1, 1, 999.99),  -- Alice bought 1 Dell Laptop
    (1, 3, 1, 29.99),   -- Alice bought 1 Wireless Mouse
    (2, 4, 1, 89.99),   -- Bob bought 1 Mechanical Keyboard
    (2, 5, 1, 19.99),   -- Bob bought 1 T-Shirt
    (3, 2, 1, 1299.99); -- Carol bought 1 MacBook Pro

-- ============================================
-- EXAMPLE QUERIES
-- ============================================

-- 1. Get all orders for a specific customer
SELECT 
    o.order_id,
    o.order_date,
    o.total_amount,
    o.status
FROM orders o
WHERE o.customer_id = 1
ORDER BY o.order_date DESC;

-- 2. Get order details with items (JOIN)
SELECT 
    o.order_id,
    c.name AS customer_name,
    o.order_date,
    p.name AS product_name,
    oi.quantity,
    oi.unit_price,
    oi.subtotal
FROM orders o
JOIN customers c ON o.customer_id = c.customer_id
JOIN order_items oi ON o.order_id = oi.order_id
JOIN products p ON oi.product_id = p.product_id
WHERE o.order_id = 1;

-- 3. Get total sales by category
SELECT 
    cat.name AS category,
    COUNT(DISTINCT o.order_id) AS total_orders,
    SUM(oi.quantity) AS items_sold,
    SUM(oi.subtotal) AS total_revenue
FROM categories cat
JOIN products p ON cat.category_id = p.category_id
JOIN order_items oi ON p.product_id = oi.product_id
JOIN orders o ON oi.order_id = o.order_id
WHERE o.status != 'cancelled'
GROUP BY cat.category_id, cat.name
ORDER BY total_revenue DESC;

-- 4. Get customer purchase history with aggregates
SELECT 
    c.customer_id,
    c.name,
    c.email,
    COUNT(o.order_id) AS total_orders,
    SUM(o.total_amount) AS total_spent,
    AVG(o.total_amount) AS avg_order_value,
    MAX(o.order_date) AS last_order_date
FROM customers c
LEFT JOIN orders o ON c.customer_id = o.customer_id
GROUP BY c.customer_id, c.name, c.email
ORDER BY total_spent DESC NULLS LAST;

-- 5. Find products that are low in stock
SELECT 
    p.product_id,
    p.name,
    cat.name AS category,
    p.stock_quantity,
    p.price
FROM products p
JOIN categories cat ON p.category_id = cat.category_id
WHERE p.stock_quantity < 100
  AND p.is_active = true
ORDER BY p.stock_quantity ASC;

-- 6. Get category hierarchy (recursive query)
WITH RECURSIVE category_tree AS (
    -- Base case: top-level categories
    SELECT 
        category_id,
        name,
        parent_category_id,
        name AS path,
        0 AS level
    FROM categories
    WHERE parent_category_id IS NULL
    
    UNION ALL
    
    -- Recursive case: child categories
    SELECT 
        c.category_id,
        c.name,
        c.parent_category_id,
        ct.path || ' > ' || c.name AS path,
        ct.level + 1 AS level
    FROM categories c
    JOIN category_tree ct ON c.parent_category_id = ct.category_id
)
SELECT 
    category_id,
    REPEAT('  ', level) || name AS indented_name,
    path,
    level
FROM category_tree
ORDER BY path;

-- ============================================
-- TRANSACTIONS EXAMPLE
-- ============================================

-- Example: Place a new order (atomic operation)
BEGIN;

-- Insert order
INSERT INTO orders (customer_id, total_amount, status, shipping_address)
VALUES (1, 119.98, 'pending', '123 Main St, City, State 12345')
RETURNING order_id;

-- Let's say the order_id returned is 4
-- Insert order items
INSERT INTO order_items (order_id, product_id, quantity, unit_price) VALUES
    (4, 3, 2, 29.99),
    (4, 4, 1, 89.99);

-- Update product stock
UPDATE products SET stock_quantity = stock_quantity - 2 WHERE product_id = 3;
UPDATE products SET stock_quantity = stock_quantity - 1 WHERE product_id = 4;

-- If everything succeeds, commit
COMMIT;

-- If there's an error, rollback
-- ROLLBACK;

-- ============================================
-- CONSTRAINTS AND DATA INTEGRITY
-- ============================================

-- Try to insert invalid data (will fail due to constraints)

-- 1. Negative price (CHECK constraint)
-- INSERT INTO products (category_id, name, price, stock_quantity)
-- VALUES (2, 'Invalid Product', -10.00, 50);
-- ERROR: new row violates check constraint "products_price_check"

-- 2. Duplicate email (UNIQUE constraint)
-- INSERT INTO customers (email, name)
-- VALUES ('alice@example.com', 'Another Alice');
-- ERROR: duplicate key value violates unique constraint "customers_email_key"

-- 3. Invalid foreign key (REFERENCES constraint)
-- INSERT INTO products (category_id, name, price)
-- VALUES (999, 'Invalid Category Product', 50.00);
-- ERROR: insert or update violates foreign key constraint "products_category_id_fkey"

-- 4. Invalid status (CHECK constraint with enum)
-- INSERT INTO orders (customer_id, total_amount, status)
-- VALUES (1, 100.00, 'invalid_status');
-- ERROR: new row violates check constraint "orders_status_check"

-- ============================================
-- VIEWS FOR COMMON QUERIES
-- ============================================

-- Create a view for order summaries
CREATE OR REPLACE VIEW order_summary AS
SELECT 
    o.order_id,
    c.name AS customer_name,
    c.email AS customer_email,
    o.order_date,
    o.status,
    COUNT(oi.order_item_id) AS item_count,
    o.total_amount
FROM orders o
JOIN customers c ON o.customer_id = c.customer_id
LEFT JOIN order_items oi ON o.order_id = oi.order_id
GROUP BY o.order_id, c.name, c.email, o.order_date, o.status, o.total_amount;

-- Query the view
SELECT * FROM order_summary WHERE status = 'delivered';

-- ============================================
-- PERFORMANCE ANALYSIS
-- ============================================

-- Analyze query performance
EXPLAIN ANALYZE
SELECT 
    c.name,
    COUNT(o.order_id) AS order_count
FROM customers c
LEFT JOIN orders o ON c.customer_id = o.customer_id
GROUP BY c.customer_id, c.name;

-- Show table statistics
SELECT 
    schemaname,
    tablename,
    n_live_tup AS row_count,
    n_dead_tup AS dead_rows,
    last_vacuum,
    last_autovacuum
FROM pg_stat_user_tables
WHERE schemaname = 'public'
ORDER BY n_live_tup DESC;
