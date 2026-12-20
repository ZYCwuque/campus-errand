USE campus_errand;

CREATE TABLE IF NOT EXISTS order_attachment (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  order_id BIGINT NOT NULL COMMENT 'Order id',
  user_id BIGINT NOT NULL COMMENT 'Uploader user id',
  type VARCHAR(32) NOT NULL COMMENT 'PUBLISH_PROOF/PICKUP_PROOF/DELIVERY_PROOF/DISPUTE_PROOF',
  file_name VARCHAR(255) NOT NULL COMMENT 'Original file name',
  file_url VARCHAR(500) NOT NULL COMMENT 'File access URL',
  file_size BIGINT NOT NULL DEFAULT 0 COMMENT 'File size in bytes',
  content_type VARCHAR(64) NOT NULL DEFAULT 'application/octet-stream' COMMENT 'MIME type',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Create time',
  PRIMARY KEY (id),
  KEY idx_order_id (order_id),
  KEY idx_user_id (user_id),
  KEY idx_type (type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Order attachments';
