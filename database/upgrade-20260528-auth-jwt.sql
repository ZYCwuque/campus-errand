-- Upgrade demo accounts from plaintext to BCrypt hash (password: 123456)
UPDATE sys_user
SET password = '$2a$10$HL2FRy8GPaccqRjMtUPSYOH7fN23h6qOun7aHH.tUD2EOVZMkSZV2'
WHERE username IN ('student', 'runner', 'admin');
