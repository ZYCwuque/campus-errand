USE campus_errand;

CREATE TABLE IF NOT EXISTS runner_location (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  order_id BIGINT NOT NULL COMMENT 'Related order id',
  runner_id BIGINT NOT NULL COMMENT 'Assigned runner id',
  latitude DECIMAL(10,6) NOT NULL COMMENT 'Latitude',
  longitude DECIMAL(10,6) NOT NULL COMMENT 'Longitude',
  accuracy DECIMAL(8,2) NOT NULL DEFAULT 0.00 COMMENT 'Accuracy in meters',
  source VARCHAR(32) NOT NULL DEFAULT 'BROWSER' COMMENT 'Location source',
  last_report_time DATETIME NOT NULL COMMENT 'Last report time',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Create time',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT 'Update time',
  PRIMARY KEY (id),
  UNIQUE KEY uk_order_id (order_id),
  KEY idx_runner_id (runner_id),
  KEY idx_last_report_time (last_report_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Latest runner location by order';

CREATE TABLE IF NOT EXISTS order_message (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  order_id BIGINT NOT NULL COMMENT 'Related order id',
  sender_id BIGINT NOT NULL COMMENT 'Sender user id',
  receiver_id BIGINT NOT NULL COMMENT 'Receiver user id',
  content VARCHAR(500) NOT NULL COMMENT 'Message content',
  message_type VARCHAR(16) NOT NULL DEFAULT 'TEXT' COMMENT 'TEXT/SYSTEM/QUICK',
  is_read TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'Read flag',
  read_at DATETIME DEFAULT NULL COMMENT 'Read time',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Create time',
  PRIMARY KEY (id),
  KEY idx_order_id_id (order_id, id),
  KEY idx_receiver_read (receiver_id, is_read),
  KEY idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Order chat messages';

CREATE TABLE IF NOT EXISTS order_add_on_request (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
  order_id BIGINT NOT NULL COMMENT 'Related order id',
  requester_id BIGINT NOT NULL COMMENT 'Student requester id',
  runner_id BIGINT NOT NULL COMMENT 'Assigned runner id',
  title VARCHAR(80) NOT NULL COMMENT 'Add-on title',
  content VARCHAR(500) NOT NULL COMMENT 'Add-on content',
  pickup_address VARCHAR(160) NOT NULL COMMENT 'Pickup address',
  delivery_address VARCHAR(160) NOT NULL COMMENT 'Delivery address',
  extra_fee DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT 'Extra fee',
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/ACCEPTED/REJECTED/CANCELED',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Create time',
  handled_at DATETIME DEFAULT NULL COMMENT 'Handled time',
  PRIMARY KEY (id),
  KEY idx_order_id (order_id),
  KEY idx_runner_status (runner_id, status),
  KEY idx_requester_status (requester_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Order add-on requests';
