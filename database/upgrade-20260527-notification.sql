USE campus_errand;

CREATE TABLE IF NOT EXISTS notification (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  user_id BIGINT NOT NULL COMMENT 'User id',
  title VARCHAR(128) NOT NULL COMMENT 'Notification title',
  content VARCHAR(500) NOT NULL COMMENT 'Notification content',
  type VARCHAR(32) NOT NULL DEFAULT 'SYSTEM' COMMENT 'SYSTEM/ORDER/WALLET/CREDIT/DISPUTE/RISK',
  related_type VARCHAR(32) DEFAULT 'SYSTEM' COMMENT 'ORDER/DISPUTE/SYSTEM',
  related_id BIGINT DEFAULT NULL COMMENT 'Related resource id',
  is_read TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'Read flag: 0 unread, 1 read',
  read_at DATETIME DEFAULT NULL COMMENT 'Read time',
  creator VARCHAR(64) DEFAULT '' COMMENT 'Creator',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Create time',
  updater VARCHAR(64) DEFAULT '' COMMENT 'Updater',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Update time',
  deleted BIT(1) NOT NULL DEFAULT b'0' COMMENT 'Logical delete',
  tenant_id BIGINT NOT NULL DEFAULT 0 COMMENT 'Tenant id',
  PRIMARY KEY (id),
  KEY idx_user_read (user_id, is_read),
  KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='In-site notifications';

INSERT INTO notification (user_id, title, content, type, related_type, related_id, is_read)
SELECT id, '欢迎来到消息中心', '后续平台关键动态会在这里提醒你。', 'SYSTEM', 'SYSTEM', NULL, 0
FROM sys_user
WHERE role IN ('STUDENT', 'RUNNER', 'ADMIN');
