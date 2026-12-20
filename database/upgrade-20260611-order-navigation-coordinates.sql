USE campus_errand;

ALTER TABLE errand_order
  ADD COLUMN pickup_latitude DECIMAL(10,6) DEFAULT NULL AFTER pickup_address,
  ADD COLUMN pickup_longitude DECIMAL(10,6) DEFAULT NULL AFTER pickup_latitude,
  ADD COLUMN delivery_latitude DECIMAL(10,6) DEFAULT NULL AFTER delivery_address,
  ADD COLUMN delivery_longitude DECIMAL(10,6) DEFAULT NULL AFTER delivery_latitude;
