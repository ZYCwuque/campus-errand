USE campus_errand;

CREATE TABLE IF NOT EXISTS common_address (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  user_id BIGINT NOT NULL COMMENT 'User id',
  name VARCHAR(64) NOT NULL COMMENT 'Address alias',
  address VARCHAR(255) NOT NULL COMMENT 'Detailed address',
  contact_name VARCHAR(64) DEFAULT '' COMMENT 'Contact name',
  contact_phone VARCHAR(32) DEFAULT '' COMMENT 'Contact phone',
  remark VARCHAR(255) DEFAULT '' COMMENT 'Remark',
  is_default TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'Default flag',
  creator VARCHAR(64) DEFAULT '' COMMENT 'Creator',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Create time',
  updater VARCHAR(64) DEFAULT '' COMMENT 'Updater',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Update time',
  deleted BIT(1) NOT NULL DEFAULT b'0' COMMENT 'Logical delete',
  tenant_id BIGINT NOT NULL DEFAULT 0 COMMENT 'Tenant id',
  PRIMARY KEY (id),
  KEY idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='User common addresses';

INSERT INTO common_address (user_id, name, address, contact_name, contact_phone, remark, is_default)
SELECT id, '南门菜鸟驿站', '学校南门菜鸟驿站 1 号窗口', nickname, phone, '升级脚本默认地址', 1
FROM sys_user
WHERE username = 'student'
  AND NOT EXISTS (
    SELECT 1 FROM common_address ca WHERE ca.user_id = sys_user.id
  );
