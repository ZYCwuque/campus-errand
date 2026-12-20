USE campus_errand;

ALTER TABLE errand_order
  ADD COLUMN is_urgent TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'Urgent flag: 0 normal, 1 urgent' AFTER remark,
  ADD COLUMN tags VARCHAR(255) DEFAULT '' COMMENT 'Task tags, comma separated' AFTER is_urgent;

UPDATE errand_order
SET
  is_urgent = CASE
    WHEN type IN ('QUEUE', 'EXPRESS') AND status IN ('PENDING', 'ACCEPTED', 'PICKED_UP') THEN 1
    ELSE 0
  END,
  tags = CASE type
    WHEN 'EXPRESS' THEN '快递,宿舍区'
    WHEN 'FOOD' THEN '食堂,需垫付'
    WHEN 'DOCUMENT' THEN '文件,教学楼'
    WHEN 'QUEUE' THEN '需排队,教学楼'
    ELSE '其他'
  END
WHERE (tags IS NULL OR tags = '');
