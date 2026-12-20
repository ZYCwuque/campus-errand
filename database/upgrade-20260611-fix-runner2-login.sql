USE campus_errand;

-- Ensure the secondary runner demo account can log in with password: 123456.
UPDATE sys_user
SET password = '$2a$10$HL2FRy8GPaccqRjMtUPSYOH7fN23h6qOun7aHH.tUD2EOVZMkSZV2',
    role = 'RUNNER',
    status = 'ACTIVE',
    credit_score = COALESCE(credit_score, 90),
    frozen_amount = COALESCE(frozen_amount, 0.00)
WHERE username = 'runner2';
