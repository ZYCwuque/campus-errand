-- 仅由并发测试中的 H2 内存数据源加载。
CREATE TABLE sys_user (
    id BIGINT PRIMARY KEY, username VARCHAR(64), password VARCHAR(128), nickname VARCHAR(64),
    role VARCHAR(32) NOT NULL, student_no VARCHAR(32), phone VARCHAR(32), status VARCHAR(32) DEFAULT 'ACTIVE',
    wallet_balance DECIMAL(10,2) NOT NULL, frozen_amount DECIMAL(10,2) NOT NULL, credit_score INT DEFAULT 100,
    creator VARCHAR(64), create_time TIMESTAMP, updater VARCHAR(64), update_time TIMESTAMP,
    deleted INT DEFAULT 0, tenant_id BIGINT
);

CREATE TABLE errand_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, order_no VARCHAR(32) NOT NULL UNIQUE,
    requester_id BIGINT NOT NULL, runner_id BIGINT, type VARCHAR(32), title VARCHAR(128),
    pickup_location_id BIGINT, pickup_address VARCHAR(255), pickup_latitude DECIMAL(10,6), pickup_longitude DECIMAL(10,6),
    delivery_location_id BIGINT, delivery_address VARCHAR(255), delivery_latitude DECIMAL(10,6), delivery_longitude DECIMAL(10,6),
    item_desc VARCHAR(500), fee DECIMAL(10,2) NOT NULL, suggested_reward DECIMAL(10,2),
    estimated_minutes INT DEFAULT 30, deadline TIMESTAMP, status VARCHAR(32) NOT NULL,
    remark VARCHAR(500), is_urgent INT, tags VARCHAR(255), is_timeout INT DEFAULT 0,
    timeout_at TIMESTAMP, timeout_reason VARCHAR(500), cancel_reason VARCHAR(500),
    cancel_by BIGINT, cancel_role VARCHAR(32), cancel_at TIMESTAMP, last_status_time TIMESTAMP,
    creator VARCHAR(64), create_time TIMESTAMP, updater VARCHAR(64), update_time TIMESTAMP,
    deleted INT DEFAULT 0, tenant_id BIGINT
);

CREATE TABLE wallet_transaction (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, order_id BIGINT NOT NULL,
    type VARCHAR(32) NOT NULL, amount DECIMAL(10,2) NOT NULL, balance_after DECIMAL(10,2) NOT NULL,
    remark VARCHAR(500)
);

CREATE TABLE payment_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id BIGINT NOT NULL, amount DECIMAL(10,2) NOT NULL,
    pay_status VARCHAR(32), pay_time TIMESTAMP
);

CREATE TABLE order_status_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id BIGINT NOT NULL, from_status VARCHAR(32),
    to_status VARCHAR(32) NOT NULL, operator_id BIGINT NOT NULL, remark VARCHAR(500),
    CONSTRAINT fail_after_wallet CHECK (remark <> 'fail-after-wallet')
);

CREATE TABLE order_cancel_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id BIGINT NOT NULL, operator_id BIGINT NOT NULL,
    operator_role VARCHAR(32), from_status VARCHAR(32), action_result VARCHAR(32),
    reason VARCHAR(500), created_at TIMESTAMP
);
