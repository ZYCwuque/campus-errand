USE campus_errand;

CREATE TABLE IF NOT EXISTS campus_location (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  name VARCHAR(128) NOT NULL COMMENT 'Location name',
  alias VARCHAR(255) DEFAULT '' COMMENT 'Aliases for search',
  type VARCHAR(32) NOT NULL COMMENT 'Location type',
  area VARCHAR(64) DEFAULT '' COMMENT 'Area',
  description VARCHAR(255) DEFAULT '' COMMENT 'Description',
  enabled TINYINT(1) NOT NULL DEFAULT 1 COMMENT 'Enabled flag',
  sort_order INT NOT NULL DEFAULT 0 COMMENT 'Sort order',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Create time',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Update time',
  PRIMARY KEY (id),
  KEY idx_enabled (enabled),
  KEY idx_type (type),
  KEY idx_area (area)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Campus location dictionary';

ALTER TABLE errand_order
  ADD COLUMN IF NOT EXISTS pickup_location_id BIGINT DEFAULT NULL COMMENT 'Pickup location dictionary id' AFTER title,
  ADD COLUMN IF NOT EXISTS delivery_location_id BIGINT DEFAULT NULL COMMENT 'Delivery location dictionary id' AFTER pickup_address;

INSERT INTO campus_location (name, alias, type, area, description, enabled, sort_order)
SELECT '南门菜鸟驿站', '菜鸟 南门 驿站', '快递点', '南区', '南门快递代取常用点', 1, 10
WHERE NOT EXISTS (SELECT 1 FROM campus_location WHERE name IN ('南门菜鸟驿站', 'South Gate Express'));
