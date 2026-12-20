USE campus_errand;

ALTER TABLE errand_order
  ADD COLUMN is_timeout TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'Timeout flag: 0 no, 1 yes' AFTER remark,
  ADD COLUMN timeout_at DATETIME DEFAULT NULL COMMENT 'Timeout mark time' AFTER is_timeout,
  ADD COLUMN timeout_reason VARCHAR(500) DEFAULT '' COMMENT 'Timeout reason' AFTER timeout_at,
  ADD COLUMN last_status_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT 'Last status change time' AFTER timeout_reason;

UPDATE errand_order
SET last_status_time = IFNULL(update_time, create_time)
WHERE last_status_time IS NULL;
