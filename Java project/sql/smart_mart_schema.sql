-- ============================================================================
-- Smart Mart - Shopping Cart Application (MySQL Database Schema)
-- ============================================================================
-- Run this script in MySQL Workbench or MySQL CLI before starting the app:
--   mysql -u root -p < sql/smart_mart_schema.sql
-- ============================================================================

CREATE DATABASE IF NOT EXISTS smart_mart
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE smart_mart;

-- ----------------------------------------------------------------------------
-- 1. Products Table
-- Stores base Product, ElectronicsProduct (warranty_months in extra_attribute),
-- and ClothingProduct (size in extra_attribute).
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS products (
    id VARCHAR(20) PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    price DECIMAL(10, 2) NOT NULL CHECK (price > 0),
    stock INT NOT NULL CHECK (stock >= 0),
    category VARCHAR(50) NOT NULL,
    extra_attribute VARCHAR(50) NOT NULL DEFAULT 'N/A',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- ----------------------------------------------------------------------------
-- 2. Orders Table
-- Stores completed customer checkout orders, payment details, and order status.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS orders (
    order_id VARCHAR(30) PRIMARY KEY,
    customer_name VARCHAR(100) NOT NULL,
    order_date DATETIME NOT NULL,
    subtotal DECIMAL(12, 2) NOT NULL,
    discount_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    final_amount DECIMAL(12, 2) NOT NULL,
    discount_policy_applied VARCHAR(100) NOT NULL,
    payment_method VARCHAR(40) NOT NULL DEFAULT 'CASH',
    payment_reference VARCHAR(60) NOT NULL DEFAULT 'N/A',
    order_status VARCHAR(20) NOT NULL DEFAULT 'PAID',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_orders_order_date (order_date),
    INDEX idx_orders_status (order_status)
);

-- ----------------------------------------------------------------------------
-- 3. Order Items Table
-- Stores line items belonging to each order with snapshot price and product name.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS order_items (
    item_id INT AUTO_INCREMENT PRIMARY KEY,
    order_id VARCHAR(30) NOT NULL,
    product_id VARCHAR(20) NOT NULL,
    product_name VARCHAR(100) NOT NULL,
    unit_price DECIMAL(10, 2) NOT NULL,
    quantity INT NOT NULL CHECK (quantity > 0),
    line_total DECIMAL(12, 2) NOT NULL,
    CONSTRAINT fk_order_items_order
        FOREIGN KEY (order_id) REFERENCES orders(order_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_order_items_product
        FOREIGN KEY (product_id) REFERENCES products(id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT,
    INDEX idx_order_items_order_id (order_id)
);

-- ----------------------------------------------------------------------------
-- Seed Default Product Catalog (matches ProductRepository initial catalog)
-- ----------------------------------------------------------------------------
INSERT IGNORE INTO products (id, name, price, stock, category, extra_attribute) VALUES
('P101', 'Gaming Laptop', 65000.00, 8, 'Electronics', '24'),
('P102', 'Wireless Mouse', 850.00, 30, 'Electronics', '12'),
('P103', 'Mechanical Keyboard', 2800.00, 15, 'Electronics', '12'),
('P104', 'Noise-Cancelling Headphones', 4500.00, 12, 'Electronics', '12'),
('P105', 'Cotton Casual Shirt', 1200.00, 25, 'Clothing', 'L'),
('P106', 'Denim Slim Jeans', 1999.00, 20, 'Clothing', '32'),
('P107', 'Sports Hoodie', 1600.00, 18, 'Clothing', 'XL'),
('P108', 'Stainless Water Bottle', 650.00, 40, 'Accessories', 'N/A'),
('P109', 'Ergonomic Desk Mat', 499.00, 35, 'Accessories', 'N/A'),
('P110', 'Laptop Backpack', 1499.00, 22, 'Accessories', 'N/A');
