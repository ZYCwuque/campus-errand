USE campus_errand;

ALTER TABLE errand_order
  ADD COLUMN IF NOT EXISTS cancel_reason VARCHAR(500) DEFAULT '' COMMENT 'Cancel reason' AFTER timeout_reason,
  ADD COLUMN IF NOT EXISTS cancel_by BIGINT DEFAULT NULL COMMENT 'Cancel operator id' AFTER cancel_reason,
  ADD COLUMN IF NOT EXISTS cancel_role VARCHAR(32) DEFAULT '' COMMENT 'Cancel operator role' AFTER cancel_by,
  ADD COLUMN IF NOT EXISTS cancel_at DATETIME DEFAULT NULL COMMENT 'Cancel time' AFTER cancel_role;

CREATE TABLE IF NOT EXISTS order_cancel_record (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  order_id BIGINT NOT NULL COMMENT 'Order id',
  operator_id BIGINT NOT NULL COMMENT 'Operator id',
  operator_role VARCHAR(32) NOT NULL COMMENT 'Operator role',
  from_status VARCHAR(32) NOT NULL COMMENT 'Status before cancel action',
  action_result VARCHAR(32) NOT NULL COMMENT 'CANCELED/RETURNED_PENDING',
  reason VARCHAR(500) NOT NULL COMMENT 'Cancel reason',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Create time',
  PRIMARY KEY (id),
  KEY idx_order_id (order_id),
  KEY idx_operator_id (operator_id),
  KEY idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Order cancel history';
