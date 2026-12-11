-- Non-destructive migration script for existing FreshMart databases.
-- Adds the customer_notifications table without modifying existing tables or backfilling historical notifications.
-- Do NOT execute against freshmart_db without explicit authorization; test on an isolated database first.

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
