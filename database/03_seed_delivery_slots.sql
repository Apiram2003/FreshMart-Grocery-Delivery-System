-- FreshMart Delivery Slot Seed Data
-- Coursework 2 – CI6115 Programming III – Student K2639217
-- MariaDB 10.4.32, freshmart_db
-- Four predefined delivery time slots.

-- 08:00 - 11:00
INSERT IGNORE INTO delivery_time_slots (slot_name, start_time, end_time, is_active)
VALUES ('08-11', '08:00:00', '11:00:00', 1);

-- 11:00 - 14:00
INSERT IGNORE INTO delivery_time_slots (slot_name, start_time, end_time, is_active)
VALUES ('11-14', '11:00:00', '14:00:00', 1);

-- 14:00 - 17:00
INSERT IGNORE INTO delivery_time_slots (slot_name, start_time, end_time, is_active)
VALUES ('14-17', '14:00:00', '17:00:00', 1);

-- 17:00 - 20:00
INSERT IGNORE INTO delivery_time_slots (slot_name, start_time, end_time, is_active)
VALUES ('17-20', '17:00:00', '20:00:00', 1);