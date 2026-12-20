USE campus_errand;

CREATE TABLE IF NOT EXISTS operation_log (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  operator_id BIGINT DEFAULT NULL COMMENT 'Operator user id',
  operator_username VARCHAR(64) NOT NULL DEFAULT '' COMMENT 'Operator username',
  operator_role VARCHAR(32) NOT NULL DEFAULT '' COMMENT 'Operator role',
  action VARCHAR(64) NOT NULL COMMENT 'Operation action code',
  target_type VARCHAR(32) NOT NULL DEFAULT '' COMMENT 'Target type',
  target_id BIGINT DEFAULT NULL COMMENT 'Target id',
  detail VARCHAR(500) DEFAULT '' COMMENT 'Operation detail',
  ip_address VARCHAR(64) DEFAULT '' COMMENT 'Request IP',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Operation time',
  PRIMARY KEY (id),
  KEY idx_operator_id (operator_id),
  KEY idx_action (action),
  KEY idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Operation audit logs';

INSERT INTO operation_log (operator_id, operator_username, operator_role, action, target_type, target_id, detail, ip_address)
VALUES
  (0, 'SYSTEM', 'SYSTEM', 'SYSTEM_RECOVER_CREDIT_SCORE', 'USER', 2, '系统自动恢复信用分 +1', 'SYSTEM');
