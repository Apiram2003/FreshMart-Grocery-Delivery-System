-- FreshMart Category Seed Data
-- Coursework 2 – CI6115 Programming III – Student K2639217
-- MariaDB 10.4.32, freshmart_db
-- Four fixed categories with delivery fees, minimum orders, discounts and taxes.

-- Vegetables
INSERT IGNORE INTO categories (prefix, name, description, minimum_order, delivery_fee, discount_rate, tax_rate)
VALUES ('VEG', 'Vegetables', 'Fresh vegetables from local farms', 2000.00, 300.00, 5.00, 5.00);

-- Fruits
INSERT IGNORE INTO categories (prefix, name, description, minimum_order, delivery_fee, discount_rate, tax_rate)
VALUES ('FRT', 'Fruits', 'Fresh fruits, seasonal selection', 2500.00, 350.00, 5.00, 5.00);

-- Dairy
INSERT IGNORE INTO categories (prefix, name, description, minimum_order, delivery_fee, discount_rate, tax_rate)
VALUES ('DRY', 'Dairy', 'Fresh dairy products', 3000.00, 400.00, 8.00, 8.00);

-- Household Essentials
INSERT IGNORE INTO categories (prefix, name, description, minimum_order, delivery_fee, discount_rate, tax_rate)
VALUES ('HHE', 'Household Essentials', ' household and daily use items', 4000.00, 500.00, 10.00, 10.00);