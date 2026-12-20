# 校园跑腿系统测试清单（答辩版）

## 1. 环境与启动

### 1.1 数据库初始化
```bash
# MySQL 8
mysql -uroot -p -e "CREATE DATABASE IF NOT EXISTS campus_errand DEFAULT CHARACTER SET utf8mb4;"
mysql -uroot -p campus_errand < database/init.sql
```

### 1.2 后端编译与运行（JDK17）
```powershell
# 如果项目同级目录存在 jdk-17.0.19+10，可以设置相对 JAVA_HOME
$env:JAVA_HOME=(Resolve-Path '..\jdk-17.0.19+10').Path
$env:Path="$env:JAVA_HOME\bin;$env:Path"
cd backend
mvn clean test
mvn spring-boot:run
```

### 1.3 前端构建与运行
```bash
cd frontend
npm install
npm run build
npm run dev
```

---

## 2. 核心业务回归项

- [ ] 登录：`student / runner / admin` 可登录，拿到 token。  
- [ ] 学生发布任务成功，订单为 `PENDING`。  
- [ ] 发布后钱包冻结：余额下降、冻结上升、流水有 `FREEZE`。  
- [ ] 跑腿员可在任务大厅接单，状态 `PENDING -> ACCEPTED`。  
- [ ] 跑腿员可标记取件，状态 `ACCEPTED -> PICKED_UP`。  
- [ ] 跑腿员可标记送达，状态 `PICKED_UP -> DELIVERED`。  
- [ ] 学生确认完成，状态 `DELIVERED -> COMPLETED`。  
- [ ] 结算正确：跑腿员余额增加，流水有 `SETTLEMENT`。  
- [ ] 评价成功，信用分记录正确（含好评恢复）。  
- [ ] 投诉可发起，管理员可处理，处理后状态与通知正确。  
- [ ] 管理员统计图表可正常展示。  
- [ ] 操作日志能看到关键动作留痕。  

---

## 3. 轻量沟通专项

- [ ] 跑腿员可发送快捷状态备注（已到达取件点/排队中/联系不上发布者/快到楼下）。  
- [ ] 学生可在订单时间线看到备注。  
- [ ] 发送备注后学生收到站内通知。  
- [ ] 异常备注场景下学生侧有取消/投诉引导。  

---

## 4. 核心接口冒烟命令（示例）

> 以下示例用 [PowerShell `Invoke-RestMethod`](https://learn.microsoft.com/powershell/module/microsoft.powershell.utility/invoke-restmethod)；也可换成 curl/Postman。

### 4.1 登录拿 token
```powershell
$base='http://localhost:8080/api'
$login = Invoke-RestMethod -Method Post -Uri "$base/auth/login" -ContentType 'application/json' -Body '{"username":"student","password":"123456"}'
$token = $login.data.token
$headers = @{ Authorization = "Bearer $token" }
```

### 4.2 查询订单列表
```powershell
Invoke-RestMethod -Method Get -Uri "$base/orders?page=1&size=10" -Headers $headers
```

### 4.3 创建订单
```powershell
$body = @{
  type='EXPRESS'
  title='接口冒烟-快递代取'
  pickupAddress='南门菜鸟驿站'
  deliveryAddress='东区宿舍3号楼'
  fee=4
  estimatedMinutes=30
  isUrgent=0
} | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "$base/orders" -Headers $headers -ContentType 'application/json' -Body $body
```

### 4.4 建议报酬
```powershell
$suggestBody = @{
  taskType='EXPRESS'
  estimatedMinutes=30
  isUrgent=1
  tags='大件,需排队'
} | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "$base/orders/reward-suggestion" -Headers $headers -ContentType 'application/json' -Body $suggestBody
```

### 4.5 通知未读数
```powershell
Invoke-RestMethod -Method Get -Uri "$base/notifications/unread-count" -Headers $headers
```

---

## 5. 常见问题排查

- Maven 报 `--release` 错误：通常是 JDK 不是 17，先确认 `JAVA_HOME`。  
- 前端 build 出现 chunk warning：是体积告警，不影响构建成功。  
- 登录失败：确认数据库已执行 `init.sql`，账号存在且密码为 `123456`。  
- 401 未授权：检查请求是否带 `Authorization: Bearer <token>`。  
