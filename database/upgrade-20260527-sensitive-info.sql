USE campus_errand;

-- Pickup code has been removed from the course project flow.
-- Keep this historical upgrade script as a compatibility cleanup for existing databases.
ALTER TABLE errand_order
  DROP COLUMN IF EXISTS pickup_code;
