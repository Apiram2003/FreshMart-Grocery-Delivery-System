-- FreshMart Grocery Delivery System Database Schema
-- Coursework 2 – CI6115 Programming III – Student K2639217
-- MariaDB 10.4.32, InnoDB, utf8mb4
-- All tables use snake_case column names.
-- Primary keys: BIGINT AUTO_INCREMENT.
-- Non-destructive installation script (uses CREATE TABLE IF NOT EXISTS; safe for empty databases).

-- --------------------------------------------------------
-- 1. Table: users
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
  id BIGINT NOT NULL AUTO_INCREMENT,
  username VARCHAR(254) DEFAULT NULL,
  email VARCHAR(254) DEFAULT NULL,
  password_hash VARCHAR(255) NOT NULL,
  role ENUM('ADMIN', 'CUSTOMER') NOT NULL DEFAULT 'CUSTOMER',
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY username (username),
  UNIQUE KEY idx_email (email),
  KEY idx_role (role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- 2. Table: customers
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS customers (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  nic VARCHAR(12) NOT NULL,
  full_name VARCHAR(100) NOT NULL,
  contact_number VARCHAR(20) NOT NULL,
  default_delivery_address TEXT NOT NULL,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY user_id (user_id),
  UNIQUE KEY nic (nic),
  KEY idx_user_id (user_id),
  KEY idx_nic (nic),
  CONSTRAINT fk_users_to_customers FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- 3. Table: categories
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS categories (
  id BIGINT NOT NULL AUTO_INCREMENT,
  name VARCHAR(50) NOT NULL,
  prefix VARCHAR(3) NOT NULL,
  description VARCHAR(200) DEFAULT NULL,
  minimum_order DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  delivery_fee DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  discount_rate DECIMAL(5,2) NOT NULL DEFAULT 0.00,
  tax_rate DECIMAL(5,2) NOT NULL DEFAULT 0.00,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY name (name),
  UNIQUE KEY prefix (prefix),
  KEY idx_prefix (prefix)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- 4. Table: products
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS products (
  id BIGINT NOT NULL AUTO_INCREMENT,
  category_id BIGINT NOT NULL,
  code VARCHAR(20) NOT NULL,
  name VARCHAR(100) NOT NULL,
  unit_price DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  stock_quantity INT UNSIGNED NOT NULL DEFAULT 0,
  stock_status ENUM('IN_STOCK', 'LOW_STOCK', 'OUT_OF_STOCK') NOT NULL DEFAULT 'OUT_OF_STOCK',
  low_stock_threshold INT UNSIGNED NOT NULL DEFAULT 10,
  manual_stock_status_override VARCHAR(20) DEFAULT NULL,
  soft_delete TINYINT(1) NOT NULL DEFAULT 0,
  description VARCHAR(500) DEFAULT NULL,
  unit_of_measurement VARCHAR(20) DEFAULT 'pcs',
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY code (code),
  KEY idx_category (category_id),
  KEY idx_code (code),
  KEY idx_stock_status (stock_status),
  CONSTRAINT fk_products_to_categories FOREIGN KEY (category_id) REFERENCES categories (id),
  CONSTRAINT chk_non_negative_stock CHECK (stock_quantity >= 0),
  CONSTRAINT chk_valid_stock_status CHECK (stock_status IN ('IN_STOCK', 'LOW_STOCK', 'OUT_OF_STOCK')),
  CONSTRAINT chk_positive_price CHECK (unit_price >= 0),
  CONSTRAINT chk_valid_threshold CHECK (low_stock_threshold >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- 5. Table: delivery_time_slots
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS delivery_time_slots (
  id BIGINT NOT NULL AUTO_INCREMENT,
  slot_name VARCHAR(20) NOT NULL,
  start_time TIME NOT NULL,
  end_time TIME NOT NULL,
  is_active TINYINT(1) NOT NULL DEFAULT 1,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_slot_name (slot_name),
  KEY idx_active (is_active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- 6. Table: carts
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS carts (
  id BIGINT NOT NULL AUTO_INCREMENT,
  customer_id BIGINT NOT NULL,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY customer_id (customer_id),
  KEY idx_customer (customer_id),
  CONSTRAINT fk_customers_to_carts FOREIGN KEY (customer_id) REFERENCES customers (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- 7. Table: cart_items
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS cart_items (
  id BIGINT NOT NULL AUTO_INCREMENT,
  cart_id BIGINT NOT NULL,
  product_id BIGINT NOT NULL,
  quantity INT NOT NULL CHECK (quantity > 0),
  unit_price DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  PRIMARY KEY (id),
  UNIQUE KEY uk_cart_product (cart_id, product_id),
  KEY idx_cart (cart_id),
  KEY idx_product (product_id),
  CONSTRAINT fk_carts_to_cart_items FOREIGN KEY (cart_id) REFERENCES carts (id) ON DELETE CASCADE,
  CONSTRAINT fk_products_to_cart_items FOREIGN KEY (product_id) REFERENCES products (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- 8. Table: orders
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS orders (
  id BIGINT NOT NULL AUTO_INCREMENT,
  code VARCHAR(20) NOT NULL,
  checkout_token VARCHAR(36) NOT NULL,
  customer_id BIGINT NOT NULL,
  customer_nic VARCHAR(12) NOT NULL,
  customer_name VARCHAR(100) NOT NULL,
  customer_email VARCHAR(254) NOT NULL,
  customer_contact VARCHAR(20) DEFAULT NULL,
  delivery_address TEXT NOT NULL,
  delivery_date DATE NOT NULL,
  delivery_slot_id BIGINT DEFAULT NULL,
  instructions TEXT DEFAULT NULL,
  status ENUM('CONFIRMED', 'PROCESSING', 'PACKED', 'OUT_FOR_DELIVERY', 'DELIVERED', 'CANCELLED') NOT NULL DEFAULT 'CONFIRMED',
  payment_status ENUM('UNPAID', 'PAID', 'CANCELLED') NOT NULL DEFAULT 'UNPAID',
  total_product_value DECIMAL(14,2) NOT NULL DEFAULT 0.00,
  total_discount DECIMAL(14,2) NOT NULL DEFAULT 0.00,
  total_delivery_fee DECIMAL(14,2) NOT NULL DEFAULT 0.00,
  total_tax DECIMAL(14,2) NOT NULL DEFAULT 0.00,
  final_payable DECIMAL(14,2) NOT NULL DEFAULT 0.00,
  order_date DATE NOT NULL DEFAULT CURDATE(),
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY code (code),
  UNIQUE KEY checkout_token (checkout_token),
  KEY delivery_slot_id (delivery_slot_id),
  KEY idx_customer (customer_id),
  KEY idx_status (status),
  KEY idx_code (code),
  KEY idx_delivery_date (delivery_date),
  KEY idx_payment_status (payment_status),
  CONSTRAINT fk_customers_to_orders FOREIGN KEY (customer_id) REFERENCES customers (id),
  CONSTRAINT fk_orders_to_delivery_slot FOREIGN KEY (delivery_slot_id) REFERENCES delivery_time_slots (id) ON DELETE SET NULL,
  CONSTRAINT chk_valid_status CHECK (status IN ('CONFIRMED', 'PROCESSING', 'PACKED', 'OUT_FOR_DELIVERY', 'DELIVERED', 'CANCELLED')),
  CONSTRAINT chk_valid_payment_status CHECK (payment_status IN ('UNPAID', 'PAID', 'CANCELLED')),
  CONSTRAINT chk_non_negative_totals CHECK (
    total_product_value >= 0 AND total_discount >= 0 AND total_delivery_fee >= 0 AND total_tax >= 0 AND final_payable >= 0
  )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- 9. Table: order_items
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS order_items (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL,
  product_id BIGINT NOT NULL,
  product_code VARCHAR(20) NOT NULL,
  product_name VARCHAR(100) NOT NULL,
  category_id BIGINT DEFAULT NULL,
  unit_price DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  quantity INT NOT NULL CHECK (quantity > 0),
  unit_of_measurement VARCHAR(20) DEFAULT 'pcs',
  discount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  subtotal DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_order (order_id),
  KEY idx_product (product_id),
  CONSTRAINT fk_orders_to_order_items FOREIGN KEY (order_id) REFERENCES orders (id),
  CONSTRAINT fk_products_to_order_items FOREIGN KEY (product_id) REFERENCES products (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- 10. Table: order_category_summaries
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS order_category_summaries (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL,
  category_id BIGINT NOT NULL,
  subtotal DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  discount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  discounted_subtotal DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  delivery_fee DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  tax_rate DECIMAL(5,2) NOT NULL DEFAULT 0.00,
  tax_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  payable_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_order_category (order_id, category_id),
  KEY idx_order (order_id),
  KEY idx_category (category_id),
  CONSTRAINT fk_orders_to_order_category_summaries FOREIGN KEY (order_id) REFERENCES orders (id),
  CONSTRAINT fk_categories_to_order_category_summaries FOREIGN KEY (category_id) REFERENCES categories (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- 11. Table: invoices
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS invoices (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL,
  invoice_number VARCHAR(20) NOT NULL,
  customer_id BIGINT NOT NULL,
  customer_nic VARCHAR(12) NOT NULL,
  customer_name VARCHAR(100) NOT NULL,
  customer_email VARCHAR(254) NOT NULL,
  customer_contact VARCHAR(20) DEFAULT NULL,
  total_product_value DECIMAL(14,2) NOT NULL DEFAULT 0.00,
  total_discount DECIMAL(14,2) NOT NULL DEFAULT 0.00,
  total_delivery_fee DECIMAL(14,2) NOT NULL DEFAULT 0.00,
  total_tax DECIMAL(14,2) NOT NULL DEFAULT 0.00,
  final_amount DECIMAL(14,2) NOT NULL DEFAULT 0.00,
  issue_timestamp TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  template_version VARCHAR(10) DEFAULT 'v1.0',
  pdf_path VARCHAR(255) DEFAULT NULL,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY order_id (order_id),
  UNIQUE KEY invoice_number (invoice_number),
  KEY customer_id (customer_id),
  KEY idx_invoice_number (invoice_number),
  CONSTRAINT fk_orders_to_invoices FOREIGN KEY (order_id) REFERENCES orders (id),
  CONSTRAINT fk_customers_to_invoices FOREIGN KEY (customer_id) REFERENCES customers (id),
  CONSTRAINT chk_invoice_finance_consistency CHECK (
    final_amount = total_product_value - total_discount + total_delivery_fee + total_tax
  )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- 12. Table: order_cancellations
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS order_cancellations (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL,
  reason_code ENUM('CHANGED_MIND', 'WRONG_PRODUCTS', 'WRONG_ADDRESS', 'WRONG_SCHEDULE', 'DUPLICATE_ORDER', 'UNAVAILABLE', 'FINANCIAL_REASON', 'STOCK_ISSUE', 'DELIVERY_ISSUE', 'OTHER') NOT NULL,
  notes TEXT DEFAULT NULL,
  responsible_user VARCHAR(100) DEFAULT NULL,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  stock_restored TINYINT(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY order_id (order_id),
  KEY idx_order (order_id),
  CONSTRAINT fk_orders_to_order_cancellations FOREIGN KEY (order_id) REFERENCES orders (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- 13. Table: order_status_history
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS order_status_history (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL,
  from_status ENUM('CONFIRMED', 'PROCESSING', 'PACKED', 'OUT_FOR_DELIVERY', 'DELIVERED', 'CANCELLED') DEFAULT NULL,
  to_status ENUM('CONFIRMED', 'PROCESSING', 'PACKED', 'OUT_FOR_DELIVERY', 'DELIVERED', 'CANCELLED') NOT NULL,
  changed_by VARCHAR(100) NOT NULL,
  notes VARCHAR(200) DEFAULT NULL,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_order (order_id),
  KEY idx_status_change (from_status, to_status),
  CONSTRAINT fk_orders_to_order_status_history FOREIGN KEY (order_id) REFERENCES orders (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- 14. Table: stock_movements
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS stock_movements (
  id BIGINT NOT NULL AUTO_INCREMENT,
  product_id BIGINT NOT NULL,
  type ENUM('INITIAL_STOCK', 'STOCK_IN', 'STOCK_OUT', 'ADJUSTMENT', 'ORDER_DEDUCTION', 'ORDER_CANCELLATION') NOT NULL,
  quantity INT UNSIGNED NOT NULL,
  previous_quantity INT UNSIGNED NOT NULL,
  new_quantity INT UNSIGNED NOT NULL,
  reason VARCHAR(100) DEFAULT NULL,
  related_order_id BIGINT DEFAULT NULL,
  responsible_user_id BIGINT DEFAULT NULL,
  responsible_user VARCHAR(100) DEFAULT NULL,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY responsible_user_id (responsible_user_id),
  KEY idx_product (product_id),
  KEY idx_type (type),
  KEY idx_order (related_order_id),
  CONSTRAINT fk_products_to_stock_movements FOREIGN KEY (product_id) REFERENCES products (id),
  CONSTRAINT fk_orders_to_stock_movements FOREIGN KEY (related_order_id) REFERENCES orders (id) ON DELETE SET NULL,
  CONSTRAINT fk_users_to_stock_movements FOREIGN KEY (responsible_user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- 15. Table: payments
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS payments (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL,
  amount DECIMAL(14,2) NOT NULL DEFAULT 0.00,
  method ENUM('COD') NOT NULL DEFAULT 'COD',
  paid_at DATETIME DEFAULT NULL,
  confirmed_by VARCHAR(100) DEFAULT NULL,
  notes VARCHAR(200) DEFAULT NULL,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY order_id (order_id),
  KEY idx_order (order_id),
  CONSTRAINT fk_orders_to_payments FOREIGN KEY (order_id) REFERENCES orders (id),
  CONSTRAINT chk_payment_method CHECK (method = 'COD')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- 16. Table: customer_notifications
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS customer_notifications (
  id BIGINT NOT NULL AUTO_INCREMENT,
  customer_id BIGINT NOT NULL,
  order_id BIGINT NOT NULL,
  order_code VARCHAR(20) NOT NULL,
  previous_status ENUM('CONFIRMED', 'PROCESSING', 'PACKED', 'OUT_FOR_DELIVERY', 'DELIVERED', 'CANCELLED') DEFAULT NULL,
  new_status ENUM('CONFIRMED', 'PROCESSING', 'PACKED', 'OUT_FOR_DELIVERY', 'DELIVERED', 'CANCELLED') NOT NULL,
  transition_key VARCHAR(64) NOT NULL,
  message VARCHAR(300) NOT NULL,
  is_read TINYINT(1) NOT NULL DEFAULT 0,
  read_ts TIMESTAMP NULL DEFAULT NULL,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uq_notif_order_transition (order_id, transition_key),
  KEY idx_customer_read_created (customer_id, is_read, create_ts),
  CONSTRAINT fk_customers_to_notifications FOREIGN KEY (customer_id) REFERENCES customers (id),
  CONSTRAINT fk_orders_to_notifications FOREIGN KEY (order_id) REFERENCES orders (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
