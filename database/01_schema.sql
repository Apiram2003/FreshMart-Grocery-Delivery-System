-- FreshMart Grocery Delivery System Database Schema
-- Coursework 2 – CI6115 Programming III – Student K2639217
-- MariaDB 10.4.32, InnoDB, utf8mb4
-- All tables use snake_case column names.
-- Primary keys: BIGINT AUTO_INCREMENT.
-- Decimal precision: DECIMAL(12,2) for monetary values.

-- --------------------------------------------------------
-- Table: users
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
  id BIGINT NOT NULL AUTO_INCREMENT,
  username VARCHAR(254) NOT NULL,
  email VARCHAR(254) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role ENUM('ADMIN', 'CUSTOMER') NOT NULL DEFAULT 'CUSTOMER',
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY idx_username (username),
  UNIQUE KEY idx_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- Table: customers
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS customers (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL UNIQUE,
  nic VARCHAR(20) NOT NULL UNIQUE,
  mobile VARCHAR(15) DEFAULT NULL,
  default_delivery_address VARCHAR(500) NOT NULL,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_user_id (user_id),
  CONSTRAINT fk_users_to_customers FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- Table: categories
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS categories (
  id BIGINT NOT NULL AUTO_INCREMENT,
  prefix VARCHAR(3) NOT NULL UNIQUE,
  name VARCHAR(50) NOT NULL UNIQUE,
  description VARCHAR(200) DEFAULT NULL,
  minimum_order DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  delivery_fee DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  discount_rate DECIMAL(5,2) NOT NULL DEFAULT 0.00,
  tax_rate DECIMAL(5,2) NOT NULL DEFAULT 0.00,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY idx_prefix (prefix)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- Table: products
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS products (
  id BIGINT NOT NULL AUTO_INCREMENT,
  category_id BIGINT NOT NULL,
  code VARCHAR(20) NOT NULL UNIQUE,
  name VARCHAR(100) NOT NULL,
  unit_price DECIMAL(12,2) NOT NULL,
  stock_quantity INT UNSIGNED NOT NULL DEFAULT 0,
  stock_status ENUM('IN_STOCK', 'LOW_STOCK', 'OUT_OF_STOCK') NOT NULL DEFAULT 'OUT_OF_STOCK',
  low_stock_threshold INT UNSIGNED NOT NULL DEFAULT 10,
  manual_stock_status_override VARCHAR(20) DEFAULT NULL,
  soft_delete TINYINT(1) NOT NULL DEFAULT 0,
  description VARCHAR(500) DEFAULT NULL,
  unit_of_measurement VARCHAR(20) NOT NULL DEFAULT 'pcs',
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY fk_category (category_id),
  KEY idx_code (code),
  KEY idx_stock_status (stock_status),
  CONSTRAINT fk_products_to_categories FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- Table: delivery_time_slots
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS delivery_time_slots (
  id BIGINT NOT NULL AUTO_INCREMENT,
  slot_name VARCHAR(20) NOT NULL UNIQUE,
  start_time TIME NOT NULL,
  end_time TIME NOT NULL,
  is_active TINYINT(1) NOT NULL DEFAULT 1,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY idx_slot_name (slot_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- Table: carts
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS carts (
  id BIGINT NOT NULL AUTO_INCREMENT,
  customer_id BIGINT NOT NULL UNIQUE,
  is_guest TINYINT(1) NOT NULL DEFAULT 0,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_customer_id (customer_id),
  CONSTRAINT fk_customers_to_carts FOREIGN KEY (customer_id) REFERENCES customers (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- Table: cart_items
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS cart_items (
  id BIGINT NOT NULL AUTO_INCREMENT,
  cart_id BIGINT NOT NULL,
  product_id BIGINT NOT NULL,
  quantity INT UNSIGNED NOT NULL,
  PRIMARY KEY (id),
  KEY idx_cart_id (cart_id),
  KEY idx_product_id (product_id),
  CONSTRAINT fk_carts_to_cart_items FOREIGN KEY (cart_id) REFERENCES carts (id) ON DELETE CASCADE,
  CONSTRAINT fk_products_to_cart_items FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE,
  CONSTRAINT chk_cart_items_positive_quantity CHECK (quantity > 0),
  UNIQUE KEY uk_cart_product (cart_id, product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- Table: orders
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS orders (
  id BIGINT NOT NULL AUTO_INCREMENT,
  customer_id BIGINT NOT NULL,
  status ENUM('CONFIRMED', 'PROCESSING', 'PACKED', 'OUT_FOR_DELIVERY', 'DELIVERED', 'CANCELLED') NOT NULL DEFAULT 'CONFIRMED',
  payment_status ENUM('UNPAID', 'PAID', 'CANCELLED') NOT NULL DEFAULT 'UNPAID',
  code VARCHAR(50) NOT NULL UNIQUE,
  total_product_value DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  total_discount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  total_delivery_fee DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  total_tax DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  final_payable DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  order_date DATE NOT NULL DEFAULT CURRENT_DATE,
  delivery_date DATE DEFAULT NULL,
  delivery_slot ENUM('08-11', '11-14', '14-17', '17-20') NOT NULL,
  instructions TEXT DEFAULT NULL,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_customer_id (customer_id),
  KEY idx_status (status),
  KEY idx_code (code),
  KEY idx_delivery_date (delivery_date),
  CONSTRAINT fk_customers_to_orders FOREIGN KEY (customer_id) REFERENCES customers (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- Table: order_items
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS order_items (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL,
  product_id BIGINT NOT NULL,
  quantity INT UNSIGNED NOT NULL,
  unit_price DECIMAL(12,2) NOT NULL,
  discount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  PRIMARY KEY (id),
  KEY idx_order_id (order_id),
  KEY idx_product_id (product_id),
  CONSTRAINT fk_orders_to_order_items FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE,
  CONSTRAINT fk_products_to_order_items FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE RESTRICT,
  CONSTRAINT chk_order_items_positive_quantity CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- Table: order_category_summaries
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS order_category_summaries (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL,
  category_id BIGINT NOT NULL,
  subtotal DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  discount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  delivery_fee DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  tax DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_order_id (order_id),
  KEY idx_category_id (category_id),
  UNIQUE KEY uk_order_category (order_id, category_id),
  CONSTRAINT fk_orders_to_order_category_summaries FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE,
  CONSTRAINT fk_categories_to_order_category_summaries FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- Table: invoices
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS invoices (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL UNIQUE,
  invoice_number VARCHAR(50) NOT NULL UNIQUE,
  customer_id BIGINT NOT NULL,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  pdf_path VARCHAR(255) DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_invoice_number (invoice_number),
  CONSTRAINT fk_orders_to_invoices FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE,
  CONSTRAINT fk_customers_to_invoices FOREIGN KEY (customer_id) REFERENCES customers (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- Table: payments
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS payments (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL UNIQUE,
  amount DECIMAL(12,2) NOT NULL,
  status ENUM('UNPAID', 'PAID', 'CANCELLED') NOT NULL DEFAULT 'UNPAID',
  paid_at DATETIME DEFAULT NULL,
  paid_by VARCHAR(100) DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_order_id (order_id),
  CONSTRAINT fk_orders_to_payments FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- Table: order_cancellations
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS order_cancellations (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL UNIQUE,
  reason_code ENUM('CHANGED_MIND', 'WRONG_PRODUCTS', 'WRONG_ADDRESS', 'WRONG_SCHEDULE', 'DUPLICATE_ORDER', 'UNAVAILABLE', 'FINANCIAL_REASON', 'STOCK_ISSUE', 'DELIVERY_ISSUE', 'OTHER') NOT NULL,
  notes VARCHAR(500) DEFAULT NULL,
  responsible_user VARCHAR(100) DEFAULT NULL,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  stock_restored TINYINT(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_order_id (order_id),
  CONSTRAINT fk_orders_to_order_cancellations FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- Table: order_status_history
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS order_status_history (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL,
  from_status ENUM('CONFIRMED', 'PROCESSING', 'PACKED', 'OUT_FOR_DELIVERY', 'DELIVERED', 'CANCELLED') NOT NULL,
  to_status ENUM('CONFIRMED', 'PROCESSING', 'PACKED', 'OUT_FOR_DELIVERY', 'DELIVERED', 'CANCELLED') NOT NULL,
  changed_by VARCHAR(100) NOT NULL,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_status_change (from_status, to_status),
  KEY idx_order_id (order_id),
  CONSTRAINT fk_orders_to_order_status_history FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --------------------------------------------------------
-- Table: stock_movements
-- --------------------------------------------------------
CREATE TABLE IF NOT EXISTS stock_movements (
  id BIGINT NOT NULL AUTO_INCREMENT,
  product_id BIGINT NOT NULL,
  type ENUM('INITIAL_STOCK', 'STOCK_IN', 'STOCK_OUT', 'ADJUSTMENT', 'ORDER_DEDUCTION', 'ORDER_CANCELLATION') NOT NULL,
  quantity INT UNSIGNED NOT NULL,
  previous_quantity INT UNSIGNED NOT NULL,
  new_quantity INT UNSIGNED NOT NULL,
  responsible_user VARCHAR(100) DEFAULT NULL,
  create_ts TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_product_id (product_id),
  KEY idx_type (type),
  CONSTRAINT fk_products_to_stock_movements FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;