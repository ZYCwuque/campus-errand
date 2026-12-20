USE campus_errand;

ALTER TABLE common_address
  ADD COLUMN latitude DECIMAL(10,6) DEFAULT NULL AFTER address,
  ADD COLUMN longitude DECIMAL(10,6) DEFAULT NULL AFTER latitude;
