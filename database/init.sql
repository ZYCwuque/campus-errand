SET NAMES utf8mb4;
CREATE DATABASE IF NOT EXISTS campus_errand DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE campus_errand;

DROP TABLE IF EXISTS dispute;
DROP TABLE IF EXISTS rating;
DROP TABLE IF EXISTS payment_record;
DROP TABLE IF EXISTS wallet_transaction;
DROP TABLE IF EXISTS order_add_on_request;
DROP TABLE IF EXISTS order_message;
DROP TABLE IF EXISTS runner_location;
DROP TABLE IF EXISTS order_attachment;
DROP TABLE IF EXISTS order_cancel_record;
DROP TABLE IF EXISTS campus_location;
DROP TABLE IF EXISTS operation_log;
DROP TABLE IF EXISTS notification;
DROP TABLE IF EXISTS common_address;
DROP TABLE IF EXISTS credit_score_log;
DROP TABLE IF EXISTS order_status_log;
DROP TABLE IF EXISTS errand_order;
DROP TABLE IF EXISTS announcement;
DROP TABLE IF EXISTS sys_user;

CREATE TABLE sys_user (
  id BIGINT NOT NULL AUTO_INCREMENT,
  username VARCHAR(64) NOT NULL,
  password VARCHAR(128) NOT NULL,
  nickname VARCHAR(64) NOT NULL,
  role VARCHAR(32) NOT NULL,
  student_no VARCHAR(32) DEFAULT '',
  phone VARCHAR(32) DEFAULT '',
  status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
  wallet_balance DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  frozen_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  credit_score INT NOT NULL DEFAULT 100,
  creator VARCHAR(64) DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater VARCHAR(64) DEFAULT '',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted BIT(1) NOT NULL DEFAULT b'0',
  tenant_id BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username),
  KEY idx_role (role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE errand_order (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_no VARCHAR(32) NOT NULL,
  requester_id BIGINT NOT NULL,
  runner_id BIGINT DEFAULT NULL,
  type VARCHAR(32) NOT NULL,
  title VARCHAR(128) NOT NULL,
  pickup_location_id BIGINT DEFAULT NULL,
  pickup_address VARCHAR(255) NOT NULL,
  pickup_latitude DECIMAL(10,6) DEFAULT NULL,
  pickup_longitude DECIMAL(10,6) DEFAULT NULL,
  delivery_location_id BIGINT DEFAULT NULL,
  delivery_address VARCHAR(255) NOT NULL,
  delivery_latitude DECIMAL(10,6) DEFAULT NULL,
  delivery_longitude DECIMAL(10,6) DEFAULT NULL,
  item_desc VARCHAR(500) DEFAULT '',
  fee DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  suggested_reward DECIMAL(10,2) NOT NULL DEFAULT 2.00,
  estimated_minutes INT NOT NULL DEFAULT 30,
  deadline DATETIME DEFAULT NULL,
  status VARCHAR(32) NOT NULL,
  remark VARCHAR(500) DEFAULT '',
  is_urgent TINYINT(1) NOT NULL DEFAULT 0,
  tags VARCHAR(255) DEFAULT '',
  is_timeout TINYINT(1) NOT NULL DEFAULT 0,
  timeout_at DATETIME DEFAULT NULL,
  timeout_reason VARCHAR(500) DEFAULT '',
  cancel_reason VARCHAR(500) DEFAULT '',
  cancel_by BIGINT DEFAULT NULL,
  cancel_role VARCHAR(32) DEFAULT '',
  cancel_at DATETIME DEFAULT NULL,
  last_status_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  creator VARCHAR(64) DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater VARCHAR(64) DEFAULT '',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted BIT(1) NOT NULL DEFAULT b'0',
  tenant_id BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_order_no (order_no),
  KEY idx_requester_id (requester_id),
  KEY idx_runner_id (runner_id),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE order_status_log (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL,
  from_status VARCHAR(32) DEFAULT '',
  to_status VARCHAR(32) NOT NULL,
  operator_id BIGINT NOT NULL,
  remark VARCHAR(500) DEFAULT '',
  creator VARCHAR(64) DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater VARCHAR(64) DEFAULT '',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted BIT(1) NOT NULL DEFAULT b'0',
  tenant_id BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_order_id (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE payment_record (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL,
  amount DECIMAL(10,2) NOT NULL,
  pay_status VARCHAR(32) NOT NULL DEFAULT 'UNPAID',
  pay_time DATETIME DEFAULT NULL,
  creator VARCHAR(64) DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater VARCHAR(64) DEFAULT '',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted BIT(1) NOT NULL DEFAULT b'0',
  tenant_id BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_order_id (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE wallet_transaction (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  order_id BIGINT DEFAULT NULL,
  type VARCHAR(32) NOT NULL,
  amount DECIMAL(10,2) NOT NULL,
  balance_after DECIMAL(10,2) NOT NULL,
  remark VARCHAR(500) DEFAULT '',
  creator VARCHAR(64) DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater VARCHAR(64) DEFAULT '',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted BIT(1) NOT NULL DEFAULT b'0',
  tenant_id BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_user_id (user_id),
  KEY idx_order_id (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE runner_location (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL,
  runner_id BIGINT NOT NULL,
  latitude DECIMAL(10,6) NOT NULL,
  longitude DECIMAL(10,6) NOT NULL,
  accuracy DECIMAL(8,2) NOT NULL DEFAULT 0.00,
  source VARCHAR(32) NOT NULL DEFAULT 'BROWSER',
  last_report_time DATETIME NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_order_id (order_id),
  KEY idx_runner_id (runner_id),
  KEY idx_last_report_time (last_report_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE order_message (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL,
  sender_id BIGINT NOT NULL,
  receiver_id BIGINT NOT NULL,
  content VARCHAR(500) NOT NULL,
  message_type VARCHAR(16) NOT NULL DEFAULT 'TEXT',
  is_read TINYINT(1) NOT NULL DEFAULT 0,
  read_at DATETIME DEFAULT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_order_id_id (order_id, id),
  KEY idx_receiver_read (receiver_id, is_read),
  KEY idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE order_add_on_request (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL,
  requester_id BIGINT NOT NULL,
  runner_id BIGINT NOT NULL,
    title VARCHAR(80) NOT NULL,
    content VARCHAR(500) NOT NULL,
    pickup_address VARCHAR(160) NOT NULL,
    pickup_latitude DECIMAL(10,6) DEFAULT NULL,
    pickup_longitude DECIMAL(10,6) DEFAULT NULL,
    delivery_address VARCHAR(160) NOT NULL,
    delivery_latitude DECIMAL(10,6) DEFAULT NULL,
    delivery_longitude DECIMAL(10,6) DEFAULT NULL,
    extra_fee DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  handled_at DATETIME DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_order_id (order_id),
  KEY idx_runner_status (runner_id, status),
  KEY idx_requester_status (requester_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE order_attachment (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  type VARCHAR(32) NOT NULL,
  file_name VARCHAR(255) NOT NULL,
  file_url VARCHAR(500) NOT NULL,
  file_size BIGINT NOT NULL DEFAULT 0,
  content_type VARCHAR(64) NOT NULL DEFAULT 'application/octet-stream',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_order_id (order_id),
  KEY idx_user_id (user_id),
  KEY idx_type (type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE order_cancel_record (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL,
  operator_id BIGINT NOT NULL,
  operator_role VARCHAR(32) NOT NULL,
  from_status VARCHAR(32) NOT NULL,
  action_result VARCHAR(32) NOT NULL,
  reason VARCHAR(500) NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_order_id (order_id),
  KEY idx_operator_id (operator_id),
  KEY idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE campus_location (
  id BIGINT NOT NULL AUTO_INCREMENT,
  name VARCHAR(128) NOT NULL,
  alias VARCHAR(255) DEFAULT '',
  type VARCHAR(32) NOT NULL,
  area VARCHAR(64) DEFAULT '',
  description VARCHAR(255) DEFAULT '',
  enabled TINYINT(1) NOT NULL DEFAULT 1,
  sort_order INT NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_enabled (enabled),
  KEY idx_type (type),
  KEY idx_area (area)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE common_address (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  name VARCHAR(64) NOT NULL,
  address VARCHAR(255) NOT NULL,
  latitude DECIMAL(10,6) DEFAULT NULL,
  longitude DECIMAL(10,6) DEFAULT NULL,
  contact_name VARCHAR(64) DEFAULT '',
  contact_phone VARCHAR(32) DEFAULT '',
  remark VARCHAR(255) DEFAULT '',
  is_default TINYINT(1) NOT NULL DEFAULT 0,
  creator VARCHAR(64) DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater VARCHAR(64) DEFAULT '',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted BIT(1) NOT NULL DEFAULT b'0',
  tenant_id BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE notification (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  title VARCHAR(128) NOT NULL,
  content VARCHAR(500) NOT NULL,
  type VARCHAR(32) NOT NULL DEFAULT 'SYSTEM',
  related_type VARCHAR(32) DEFAULT 'SYSTEM',
  related_id BIGINT DEFAULT NULL,
  is_read TINYINT(1) NOT NULL DEFAULT 0,
  read_at DATETIME DEFAULT NULL,
  creator VARCHAR(64) DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater VARCHAR(64) DEFAULT '',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted BIT(1) NOT NULL DEFAULT b'0',
  tenant_id BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_user_read (user_id, is_read),
  KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE operation_log (
  id BIGINT NOT NULL AUTO_INCREMENT,
  operator_id BIGINT DEFAULT NULL,
  operator_username VARCHAR(64) NOT NULL DEFAULT '',
  operator_role VARCHAR(32) NOT NULL DEFAULT '',
  action VARCHAR(64) NOT NULL,
  target_type VARCHAR(32) NOT NULL DEFAULT '',
  target_id BIGINT DEFAULT NULL,
  detail VARCHAR(500) DEFAULT '',
  ip_address VARCHAR(64) DEFAULT '',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_operator_id (operator_id),
  KEY idx_action (action),
  KEY idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE credit_score_log (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  order_id BIGINT DEFAULT NULL,
  change_value INT NOT NULL,
  score_after INT NOT NULL,
  reason VARCHAR(500) NOT NULL,
  creator VARCHAR(64) DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater VARCHAR(64) DEFAULT '',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted BIT(1) NOT NULL DEFAULT b'0',
  tenant_id BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_user_id (user_id),
  KEY idx_order_id (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE rating (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL,
  from_user_id BIGINT NOT NULL,
  to_user_id BIGINT NOT NULL,
  score INT NOT NULL,
  content VARCHAR(500) DEFAULT '',
  creator VARCHAR(64) DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater VARCHAR(64) DEFAULT '',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted BIT(1) NOT NULL DEFAULT b'0',
  tenant_id BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_order_id (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE dispute (
  id BIGINT NOT NULL AUTO_INCREMENT,
  order_id BIGINT NOT NULL,
  initiator_id BIGINT NOT NULL,
  reason VARCHAR(500) NOT NULL,
  status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
  admin_result VARCHAR(500) DEFAULT '',
  creator VARCHAR(64) DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater VARCHAR(64) DEFAULT '',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted BIT(1) NOT NULL DEFAULT b'0',
  tenant_id BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_order_id (order_id),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE announcement (
  id BIGINT NOT NULL AUTO_INCREMENT,
  title VARCHAR(128) NOT NULL,
  content TEXT NOT NULL,
  visible BIT(1) NOT NULL DEFAULT b'1',
  publish_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  creator VARCHAR(64) DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater VARCHAR(64) DEFAULT '',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted BIT(1) NOT NULL DEFAULT b'0',
  tenant_id BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;


-- Clean demo seed: initialize only the required accounts and campus locations.
-- Business tables remain empty so the demo dashboard starts without historical todos.

INSERT INTO campus_location (id, name, alias, type, area, description, enabled, sort_order) VALUES
(1, '南门菜鸟驿站', '南门快递站 菜鸟驿站', '快递点', '南区', '南门附近快递代取点', 1, 10),
(2, '北门快递服务中心', '北门快递站 驿站', '快递点', '北区', '北门附近快递集中取件点', 1, 20),
(3, '第一食堂', '一食堂 学生食堂', '食堂', '中区', '学生日常用餐主食堂', 1, 30),
(4, '第二食堂', '二食堂 西区食堂', '食堂', '西区', '西区常用食堂', 1, 40),
(5, '东区宿舍', '东苑宿舍 东区宿舍楼', '宿舍区', '东区', '东区学生宿舍片区', 1, 50),
(6, '西区宿舍', '西苑宿舍 西区宿舍楼', '宿舍区', '西区', '西区学生宿舍片区', 1, 60),
(7, '图书馆', '校图书馆 中心图书馆', '图书馆', '中区', '校园中心图书馆', 1, 70),
(8, '明德楼 A 座', '明德楼 教学楼A', '教学楼', '中区', '常用教学楼与办公区域', 1, 80),
(9, '校医院', '校园医院 医务室', '其他', '东区', '校内医疗服务点', 1, 90),
(10, '南门便利店', '校门口超市 便利店', '超市', '南区', '南门外侧常用采购点', 1, 100);

INSERT INTO sys_user (
  id, username, password, nickname, role, student_no, phone, status,
  wallet_balance, frozen_amount, credit_score, creator, updater, deleted, tenant_id
) VALUES
(1, 'student', '$2a$10$HL2FRy8GPaccqRjMtUPSYOH7fN23h6qOun7aHH.tUD2EOVZMkSZV2', 'Student Demo', 'STUDENT', '20230001', '13800000001', 'ACTIVE', 88.00, 0.00, 100, 'seed', 'seed', b'0', 0),
(2, 'runner', '$2a$10$HL2FRy8GPaccqRjMtUPSYOH7fN23h6qOun7aHH.tUD2EOVZMkSZV2', 'Runner Demo', 'RUNNER', '20230002', '13800000002', 'ACTIVE', 23.50, 0.00, 100, 'seed', 'seed', b'0', 0),
(3, 'admin', '$2a$10$HL2FRy8GPaccqRjMtUPSYOH7fN23h6qOun7aHH.tUD2EOVZMkSZV2', 'Admin Demo', 'ADMIN', 'A0001', '13800000003', 'ACTIVE', 0.00, 0.00, 0, 'seed', 'seed', b'0', 0),
(4, 'runner2', '$2a$10$HL2FRy8GPaccqRjMtUPSYOH7fN23h6qOun7aHH.tUD2EOVZMkSZV2', 'Runner2 Demo', 'RUNNER', '20230004', '13800000004', 'ACTIVE', 23.50, 0.00, 100, 'seed', 'seed', b'0', 0);
