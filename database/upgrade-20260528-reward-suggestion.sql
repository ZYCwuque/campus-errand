USE campus_errand;

ALTER TABLE errand_order
  ADD COLUMN IF NOT EXISTS suggested_reward DECIMAL(10,2) NOT NULL DEFAULT 2.00 COMMENT 'Suggested reward' AFTER fee;
