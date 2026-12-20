USE campus_errand;

SET @drop_delivery_confirm_code_sql = (
  SELECT IF(
    COUNT(*) > 0,
    'ALTER TABLE errand_order DROP COLUMN delivery_confirm_code',
    'SELECT 1'
  )
  FROM information_schema.columns
  WHERE table_schema = DATABASE()
    AND table_name = 'errand_order'
    AND column_name = 'delivery_confirm_code'
);

PREPARE drop_delivery_confirm_code_stmt FROM @drop_delivery_confirm_code_sql;
EXECUTE drop_delivery_confirm_code_stmt;
DEALLOCATE PREPARE drop_delivery_confirm_code_stmt;
