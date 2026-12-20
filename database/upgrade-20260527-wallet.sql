USE campus_errand;

ALTER TABLE sys_user
  ADD COLUMN wallet_balance DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT 'Available wallet balance' AFTER status,
  ADD COLUMN frozen_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT 'Frozen order amount' AFTER wallet_balance,
  ADD COLUMN credit_score INT NOT NULL DEFAULT 100 COMMENT 'User credit score' AFTER frozen_amount;

ALTER TABLE errand_order
  ADD COLUMN estimated_minutes INT NOT NULL DEFAULT 30 COMMENT 'Estimated duration in minutes' AFTER fee;

CREATE TABLE IF NOT EXISTS wallet_transaction (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  user_id BIGINT NOT NULL COMMENT 'User id',
  order_id BIGINT DEFAULT NULL COMMENT 'Related order id',
  type VARCHAR(32) NOT NULL COMMENT 'RECHARGE/PAY/FREEZE/REFUND/SETTLEMENT/WITHDRAW',
  amount DECIMAL(10,2) NOT NULL COMMENT 'Transaction amount',
  balance_after DECIMAL(10,2) NOT NULL COMMENT 'Balance after transaction',
  remark VARCHAR(500) DEFAULT '' COMMENT 'Remark',
  creator VARCHAR(64) DEFAULT '' COMMENT 'Creator',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Create time',
  updater VARCHAR(64) DEFAULT '' COMMENT 'Updater',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Update time',
  deleted BIT(1) NOT NULL DEFAULT b'0' COMMENT 'Logical delete',
  tenant_id BIGINT NOT NULL DEFAULT 0 COMMENT 'Tenant id',
  PRIMARY KEY (id),
  KEY idx_user_id (user_id),
  KEY idx_order_id (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Wallet transactions';

CREATE TABLE IF NOT EXISTS credit_score_log (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  user_id BIGINT NOT NULL COMMENT 'User id',
  order_id BIGINT DEFAULT NULL COMMENT 'Related order id',
  change_value INT NOT NULL COMMENT 'Credit score change',
  score_after INT NOT NULL COMMENT 'Score after change',
  reason VARCHAR(500) NOT NULL COMMENT 'Change reason',
  creator VARCHAR(64) DEFAULT '' COMMENT 'Creator',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Create time',
  updater VARCHAR(64) DEFAULT '' COMMENT 'Updater',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Update time',
  deleted BIT(1) NOT NULL DEFAULT b'0' COMMENT 'Logical delete',
  tenant_id BIGINT NOT NULL DEFAULT 0 COMMENT 'Tenant id',
  PRIMARY KEY (id),
  KEY idx_user_id (user_id),
  KEY idx_order_id (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Credit score change logs';

UPDATE sys_user SET wallet_balance = 88.00, credit_score = 98 WHERE username = 'student';
UPDATE sys_user SET wallet_balance = 23.50, credit_score = 96 WHERE username = 'runner';

INSERT INTO wallet_transaction (user_id, type, amount, balance_after, remark)
SELECT id, 'RECHARGE', wallet_balance, wallet_balance, '升级脚本初始化余额'
FROM sys_user
WHERE role IN ('STUDENT', 'RUNNER') AND wallet_balance > 0;

INSERT INTO credit_score_log (user_id, change_value, score_after, reason)
SELECT id, credit_score, credit_score, '升级脚本初始化信用分'
FROM sys_user
WHERE role IN ('STUDENT', 'RUNNER');
