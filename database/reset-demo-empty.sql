USE campus_errand;

SET FOREIGN_KEY_CHECKS = 0;

TRUNCATE TABLE dispute;
TRUNCATE TABLE order_status_log;
TRUNCATE TABLE rating;
TRUNCATE TABLE wallet_transaction;
TRUNCATE TABLE payment_record;
TRUNCATE TABLE notification;
TRUNCATE TABLE operation_log;
TRUNCATE TABLE order_attachment;
TRUNCATE TABLE order_cancel_record;
TRUNCATE TABLE credit_score_log;
TRUNCATE TABLE errand_order;

-- If you also want no announcement items, keep this line.
TRUNCATE TABLE announcement;

SET FOREIGN_KEY_CHECKS = 1;

-- Keep demo users but normalize account fields.
UPDATE sys_user
SET wallet_balance = CASE role
    WHEN 'STUDENT' THEN 88.00
    WHEN 'RUNNER' THEN 23.50
    ELSE 0.00
END,
frozen_amount = 0.00,
credit_score = CASE
    WHEN role IN ('STUDENT', 'RUNNER') THEN 100
    ELSE credit_score
END,
status = 'ACTIVE'
WHERE username IN ('student', 'runner', 'admin', 'student2', 'runner2');

UPDATE sys_user
SET password = '$2a$10$HL2FRy8GPaccqRjMtUPSYOH7fN23h6qOun7aHH.tUD2EOVZMkSZV2',
    role = 'RUNNER',
    status = 'ACTIVE',
    credit_score = COALESCE(credit_score, 90)
WHERE username = 'runner2';

