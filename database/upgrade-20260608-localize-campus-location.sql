USE campus_errand;

UPDATE errand_order o
JOIN campus_location source ON source.name = '南门菜鸟驿站'
JOIN campus_location target ON target.name = 'South Gate Express'
SET o.pickup_location_id = target.id
WHERE o.pickup_location_id = source.id
  AND source.id <> target.id;

UPDATE errand_order o
JOIN campus_location source ON source.name = '南门菜鸟驿站'
JOIN campus_location target ON target.name = 'South Gate Express'
SET o.delivery_location_id = target.id
WHERE o.delivery_location_id = source.id
  AND source.id <> target.id;

DELETE source
FROM campus_location source
JOIN campus_location target ON target.name = 'South Gate Express'
WHERE source.name = '南门菜鸟驿站'
  AND source.id <> target.id;

UPDATE campus_location
SET name = '南门菜鸟驿站',
    alias = '南门快递站 菜鸟驿站',
    type = '快递点',
    area = '南区',
    description = '南门附近快递代取点'
WHERE id = 1 OR name = 'South Gate Express';

UPDATE campus_location
SET name = '北门快递服务中心',
    alias = '北门快递站 驿站',
    type = '快递点',
    area = '北区',
    description = '北门附近快递集中取件点'
WHERE id = 2 OR name = 'North Gate Express';

UPDATE campus_location
SET name = '第一食堂',
    alias = '一食堂 学生食堂',
    type = '食堂',
    area = '中区',
    description = '学生日常用餐主食堂'
WHERE id = 3 OR name = 'Canteen One';

UPDATE campus_location
SET name = '第二食堂',
    alias = '二食堂 西区食堂',
    type = '食堂',
    area = '西区',
    description = '西区常用食堂'
WHERE id = 4 OR name = 'Canteen Two';

UPDATE campus_location
SET name = '东区宿舍',
    alias = '东苑宿舍 东区宿舍楼',
    type = '宿舍区',
    area = '东区',
    description = '东区学生宿舍片区'
WHERE id = 5 OR name = 'East Dorm';

UPDATE campus_location
SET name = '西区宿舍',
    alias = '西苑宿舍 西区宿舍楼',
    type = '宿舍区',
    area = '西区',
    description = '西区学生宿舍片区'
WHERE id = 6 OR name = 'West Dorm';

UPDATE campus_location
SET name = '图书馆',
    alias = '校图书馆 中心图书馆',
    type = '图书馆',
    area = '中区',
    description = '校园中心图书馆'
WHERE id = 7 OR name = 'Library';

UPDATE campus_location
SET name = '明德楼 A 座',
    alias = '明德楼 教学楼A',
    type = '教学楼',
    area = '中区',
    description = '常用教学楼与办公区域'
WHERE id = 8 OR name = 'Teaching Building A';

UPDATE campus_location
SET name = '校医院',
    alias = '校园医院 医务室',
    type = '其他',
    area = '东区',
    description = '校内医疗服务点'
WHERE id = 9 OR name = 'Campus Hospital';

UPDATE campus_location
SET name = '南门便利店',
    alias = '校门口超市 便利店',
    type = '超市',
    area = '南区',
    description = '南门外侧常用采购点'
WHERE id = 10 OR name = 'Gate Store';
