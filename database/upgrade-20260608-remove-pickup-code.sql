USE campus_errand;

ALTER TABLE errand_order
  DROP COLUMN IF EXISTS pickup_code;
