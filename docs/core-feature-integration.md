# 核心功能前后端与数据库协作讲解

本文从“功能如何被用户触发”出发，说明校园跑腿系统中每一个核心功能是如何由前端、后端和数据库配合实现的。

项目整体技术栈：

- 前端：Vue 3 + TypeScript + Vite + Element Plus。
- 后端：Spring Boot 3 + MyBatis Plus。
- 数据库：MySQL 8。

系统主链路可以理解为：

```text
用户在 Vue 页面操作
  -> 页面组件触发 App.vue 中的业务方法
  -> frontend/src/api/index.ts 调用后端接口
  -> JwtAuthFilter 校验 token 并写入当前用户 id
  -> Controller 接收请求并覆盖可信操作者 id
  -> ServiceImpl 执行业务规则
  -> Mapper 读写 MySQL 表
  -> ApiResponse 返回给前端
  -> 前端刷新页面状态、列表、详情、钱包、通知
```

## 一、通用协作规则

### 1. 前端统一 API 出口

核心文件：

```text
frontend/src/api/index.ts
frontend/src/api/types.ts
frontend/src/App.vue
```

`api/index.ts` 负责：

- 创建 axios 实例，默认后端地址为 `http://localhost:8080/api`。
- 从 `localStorage` 读取 `token`，自动加到请求头：

```text
Authorization: Bearer xxxxx
```

- 解包后端统一响应 `ApiResponse<T>`。
- 对外导出登录、订单、钱包、通知、投诉、地点、地址等所有业务接口函数。

页面组件一般不直接写 axios 请求，而是通过 `App.vue` 调用 `api/index.ts` 中的方法。这样前端接口地址、错误处理和 token 携带规则都集中在一处。

### 2. 后端统一响应和鉴权

核心文件：

```text
backend/src/main/java/com/example/campuserrand/common/ApiResponse.java
backend/src/main/java/com/example/campuserrand/common/BusinessException.java
backend/src/main/java/com/example/campuserrand/common/GlobalExceptionHandler.java
backend/src/main/java/com/example/campuserrand/security/JwtAuthFilter.java
backend/src/main/java/com/example/campuserrand/security/CurrentUserContext.java
backend/src/main/java/com/example/campuserrand/security/JwtTokenService.java
```

后端统一返回：

```json
{
  "code": 200,
  "message": "success",
  "data": {}
}
```

除 `/api/auth/**`、Swagger 等公开路径外，所有 `/api/**` 请求都会经过 `JwtAuthFilter`：

1. 读取 `Authorization` 请求头。
2. 解析 JWT。
3. 把 token 中的用户 id 写入当前请求上下文。
4. 同时兼容性写入 `X-User-Id`，供旧控制器参数读取。

因此，订单发布、接单、评价、投诉等关键动作不会信任前端传来的 `requesterId`、`operatorId`、`fromUserId`，而是以后端解析出的当前登录用户为准。

### 3. 数据库基础表

核心脚本：

```text
database/init.sql
database/upgrade-*.sql
```

主要业务表：

| 表名 | 作用 |
| --- | --- |
| `sys_user` | 用户、角色、钱包余额、冻结金额、信用分 |
| `errand_order` | 订单主表，保存任务类型、地址、状态、报酬、取消、超时等 |
| `order_status_log` | 订单状态轨迹和轻量备注 |
| `payment_record` | 订单冻结、支付、退款等支付记录 |
| `wallet_transaction` | 钱包流水，包含充值、冻结、退款、结算、提现 |
| `order_attachment` | 订单图片凭证记录 |
| `order_cancel_record` | 取消订单记录 |
| `campus_location` | 校园地点字典 |
| `common_address` | 学生常用地址 |
| `notification` | 站内消息 |
| `operation_log` | 操作审计日志 |
| `credit_score_log` | 信用分变动记录 |
| `rating` | 评价 |
| `dispute` | 投诉 |
| `announcement` | 公告 |

## 二、登录与注册

### 前端如何触发

核心文件：

```text
frontend/src/views/LoginView.vue
frontend/src/App.vue
frontend/src/api/index.ts
```

登录页收集账号和密码，`App.vue` 中的登录方法调用：

```text
POST /api/auth/login
```

注册调用：

```text
POST /api/auth/register
```

登录成功后，前端会：

1. 保存返回的用户信息到 `currentUser`。
2. 保存 `token` 到 `localStorage`。
3. 根据角色切换到不同首页：
   - `STUDENT`：学生首页。
   - `RUNNER`：任务大厅或跑腿员首页。
   - `ADMIN`：后台管理。

### 后端如何处理

核心文件：

```text
backend/src/main/java/com/example/campuserrand/controller/AuthController.java
backend/src/main/java/com/example/campuserrand/service/impl/AuthServiceImpl.java
backend/src/main/java/com/example/campuserrand/security/JwtTokenService.java
```

登录流程：

```text
AuthController.login()
  -> AuthServiceImpl.login()
  -> sys_user 按 username 查询用户
  -> BCrypt 校验密码
  -> JwtTokenService.generateToken(userId)
  -> 返回 LoginVO
```

注册流程：

```text
AuthController.register()
  -> AuthServiceImpl.register()
  -> 检查 username 是否重复
  -> BCrypt 加密密码
  -> 写入 sys_user
  -> 返回 LoginVO
```

### 数据库如何配合

主要表：

```text
sys_user
operation_log
```

`sys_user` 保存用户名、密码哈希、昵称、角色、手机号、钱包余额、冻结金额、信用分和账号状态。

登录成功会写入操作日志，便于管理员后续审计。

## 三、角色工作台与页面路由

### 前端如何组织

核心文件：

```text
frontend/src/App.vue
frontend/src/components/layout/AppSidebar.vue
frontend/src/components/layout/AppTopbar.vue
frontend/src/views/HomeView.vue
frontend/src/views/TaskPoolView.vue
frontend/src/views/AdminDashboardView.vue
```

当前项目没有使用独立路由库，而是由 `App.vue` 维护 `activeView`。不同角色看到的菜单和页面不同：

- 学生：首页、发布任务、我的任务、钱包充值、常用地址、通知、个人资料。
- 跑腿员：任务大厅、我的任务、收益提现、通知、个人资料。
- 管理员：后台总览、投诉、公告、用户、日志、校园地点。

### 后端如何配合

角色信息来自登录返回的 `LoginVO.role`，后续接口再通过 JWT 确认当前用户身份。

关键接口：

```text
GET /api/users/{id}
GET /api/orders
GET /api/admin/dashboard
GET /api/runners/me/eligibility
```

### 数据库如何配合

主要表：

```text
sys_user
errand_order
dispute
notification
wallet_transaction
```

不同工作台只是前端展示入口不同，真实数据仍来自后端按角色和条件筛出的业务表。

## 四、学生发布任务

### 当前任务类型

学生当前主要发布四类任务：

| 类型 | 中文含义 | 当前页面规则 |
| --- | --- | --- |
| `EXPRESS` | 快递代取 | 填取件地址、送达地点、物品说明 |
| `FOOD` | 食堂代买 | 填取件地址、送达地点、物品说明 |
| `SHOPPING` | 代买采购 | 选择就近购买或指定店铺，不显示取件地址 |
| `HELP` | 帮个忙 | 只填服务地址和详细诉求 |

历史类型 `DOCUMENT`、`QUEUE`、`OTHER` 已在前端合并为 `HELP`，后端费用建议仍兼容旧类型。

### 前端如何触发

核心文件：

```text
frontend/src/views/HomeView.vue
frontend/src/views/PublishOrderView.vue
frontend/src/App.vue
frontend/src/api/index.ts
frontend/src/api/types.ts
```

学生可以从首页快捷入口进入发布页。套用模板后，前端直接进入填写任务信息步骤。

`PublishOrderView.vue` 负责：

- 展示任务模板卡片。
- 根据任务类型显示不同字段。
- 自动请求建议报酬。
- 根据常用地址和校园地点提供输入建议。
- 如果学生手动输入了未保存地址，询问是否保存为常用地址。
- 提交前检查余额是否足够冻结费用。

提交时，`App.vue` 调用：

```text
POST /api/orders
```

请求体类型是 `OrderCreatePayload`，核心字段包括：

```text
type
title
pickupLocationId
pickupAddress
deliveryLocationId
deliveryAddress
itemDesc
fee
suggestedReward
estimatedMinutes
deadline
remark
isUrgent
tags
```

特殊处理：

- `SHOPPING` 选择“骑手就近购买”时，前端把 `pickupAddress` 写成“骑手就近购买”，并打上“就近购买”标签。
- `SHOPPING` 选择“指定店铺购买”时，前端把店铺名写入 `pickupAddress`，并打上“指定店铺”标签。
- `HELP` 只让学生填写服务地址，但为了兼容当前订单表结构，前端会把服务地址同步到 `pickupAddress` 和 `deliveryAddress`。

### 后端如何处理

核心文件：

```text
backend/src/main/java/com/example/campuserrand/controller/OrderController.java
backend/src/main/java/com/example/campuserrand/dto/OrderCreateRequest.java
backend/src/main/java/com/example/campuserrand/service/impl/OrderServiceImpl.java
```

发布流程：

```text
OrderController.create()
  -> 用 JWT 中的当前用户 id 覆盖 requesterId
  -> OrderServiceImpl.createOrder()
  -> 校验学生身份、账号状态、金额、耗时、地址、地点可用性
  -> 生成 order_no
  -> 写入 errand_order，状态为 PENDING
  -> 从学生 wallet_balance 扣除 fee
  -> 增加学生 frozen_amount
  -> 写入 wallet_transaction，类型 FREEZE
  -> 写入 payment_record，状态 FROZEN
  -> 写入 order_status_log
  -> 写入 operation_log
```

### 数据库如何配合

主要表：

```text
errand_order
sys_user
wallet_transaction
payment_record
order_status_log
operation_log
campus_location
common_address
```

关键变化：

- `errand_order.status = PENDING`。
- `sys_user.wallet_balance` 减少。
- `sys_user.frozen_amount` 增加。
- `wallet_transaction.type = FREEZE`。
- `payment_record.pay_status = FROZEN`。

因此，发布任务不是单纯插入订单，而是同时建立订单、资金冻结和状态证据链。

## 五、建议报酬

### 前端如何触发

核心文件：

```text
frontend/src/views/PublishOrderView.vue
frontend/src/api/index.ts
```

发布页监听任务类型、预计耗时、加急、标签、取件地点、送达地点等字段变化，调用：

```text
POST /api/orders/reward-suggestion
```

前端拿到返回值后展示：

- 建议报酬。
- 基础报酬。
- 计算明细。
- “一键使用建议报酬”按钮。

学生仍然可以手动调整最终报酬。

### 后端如何处理

核心文件：

```text
backend/src/main/java/com/example/campuserrand/dto/RewardSuggestionRequest.java
backend/src/main/java/com/example/campuserrand/vo/RewardSuggestionVO.java
backend/src/main/java/com/example/campuserrand/service/impl/OrderServiceImpl.java
```

后端根据这些因素计算：

- 任务类型：`EXPRESS`、`FOOD`、`SHOPPING`、`HELP`。
- 是否加急。
- 预计耗时。
- 标签。
- 取件地点和送达地点是否跨区域。

### 数据库如何配合

建议报酬接口本身通常只读地点表：

```text
campus_location
```

学生发布订单时，最终报酬会写入：

```text
errand_order.fee
errand_order.suggested_reward
```

## 六、常用地址

### 前端如何触发

核心文件：

```text
frontend/src/views/CommonAddressView.vue
frontend/src/views/PublishOrderView.vue
frontend/src/App.vue
frontend/src/api/index.ts
```

常用地址页面用于集中管理地址；发布任务页面也会在学生输入新地址后询问是否保存。

接口：

```text
GET /api/addresses
POST /api/addresses
PUT /api/addresses/{id}
DELETE /api/addresses/{id}
POST /api/addresses/{id}/default
```

当前发布页已经把“常用取件地址/取件地址”合并为取件地址，把“常用送达地址/送达地点”合并为送达地点。输入框既可以从下拉建议中选择，也可以直接手动编辑。

### 后端如何处理

核心文件：

```text
backend/src/main/java/com/example/campuserrand/controller/CommonAddressController.java
backend/src/main/java/com/example/campuserrand/dto/CommonAddressRequest.java
backend/src/main/java/com/example/campuserrand/service/impl/CommonAddressServiceImpl.java
```

后端规则：

- 当前用户 id 来自 token。
- 用户只能查看和维护自己的常用地址。
- 设置默认地址时，会先清除该用户其他默认地址。

### 数据库如何配合

主要表：

```text
common_address
```

核心字段：

```text
user_id
name
address
contact_name
contact_phone
remark
is_default
```

发布订单时，常用地址不会强制绑定到订单表。它的作用是帮助前端快速填充订单地址。真正进入订单的是文本地址字段。

## 七、校园地点字典

### 前端如何触发

核心文件：

```text
frontend/src/views/PublishOrderView.vue
frontend/src/views/TaskPoolView.vue
frontend/src/views/AdminDashboardView.vue
frontend/src/api/index.ts
```

普通用户读取启用地点：

```text
GET /api/locations/enabled
```

管理员维护地点：

```text
GET /api/admin/locations
POST /api/admin/locations
PUT /api/admin/locations/{id}
DELETE /api/admin/locations/{id}
POST /api/admin/locations/{id}/enable
POST /api/admin/locations/{id}/disable
```

前端会根据任务类型做地点展示：

- 快递代取优先使用快递点和宿舍区。
- 食堂代买优先使用食堂和宿舍区。
- 代买采购不再显示取件地点。
- 帮个忙只显示服务地址。

### 后端如何处理

核心文件：

```text
backend/src/main/java/com/example/campuserrand/controller/CampusLocationController.java
backend/src/main/java/com/example/campuserrand/controller/AdminLocationController.java
backend/src/main/java/com/example/campuserrand/service/impl/CampusLocationServiceImpl.java
```

后端负责：

- 查询所有地点。
- 查询启用地点。
- 管理员新增、编辑、删除、启用、禁用地点。
- 发布订单和建议报酬时校验地点是否存在且可用。

### 数据库如何配合

主要表：

```text
campus_location
```

核心字段：

```text
name
alias
type
area
description
enabled
sort_order
```

`init.sql` 中已经预置中文地点，例如南门菜鸟驿站、北门快递服务中心、第一食堂、第二食堂、东区宿舍、西区宿舍、图书馆、明德楼 A 座、校医院、南门便利店。

## 八、任务大厅与订单列表

### 前端如何触发

核心文件：

```text
frontend/src/views/TaskPoolView.vue
frontend/src/views/MyOrdersView.vue
frontend/src/components/order/OrderCard.vue
frontend/src/components/order/OrderStatusTag.vue
frontend/src/App.vue
frontend/src/api/index.ts
```

任务大厅用于跑腿员浏览待接单任务；我的任务用于学生和跑腿员查看自己相关订单。

接口：

```text
GET /api/orders
GET /api/orders/{id}
```

列表支持按以下条件筛选：

```text
status
requesterId
runnerId
isTimeout
urgent
tag
pickupLocationId
deliveryLocationId
area
locationType
page
size
```

### 后端如何处理

核心文件：

```text
backend/src/main/java/com/example/campuserrand/controller/OrderController.java
backend/src/main/java/com/example/campuserrand/service/impl/OrderServiceImpl.java
```

列表查询进入 `OrderServiceImpl.pageOrders()`，使用 MyBatis Plus 条件查询 `errand_order`。

详情接口会校验权限：

- 管理员可以看全部。
- 发布者可以看自己的订单。
- 接单跑腿员可以看自己接到的订单。
- 待接单订单允许跑腿员在大厅查看。

### 数据库如何配合

主要表：

```text
errand_order
campus_location
dispute
rating
order_status_log
order_attachment
```

列表主要查订单主表；详情页会额外加载状态日志、投诉、评价、图片凭证等关联数据。

## 九、跑腿员接单与资格校验

### 前端如何触发

核心文件：

```text
frontend/src/views/TaskPoolView.vue
frontend/src/components/order/OrderCard.vue
frontend/src/App.vue
frontend/src/api/index.ts
```

跑腿员进入任务大厅时，前端先加载接单资格：

```text
GET /api/runners/me/eligibility
```

点击接单时调用：

```text
POST /api/orders/{id}/accept
```

如果当前不可接单，前端会在任务大厅提示原因，例如信用分不足、有投诉中订单、未完成订单过多。

### 后端如何处理

核心文件：

```text
backend/src/main/java/com/example/campuserrand/controller/RunnerController.java
backend/src/main/java/com/example/campuserrand/service/impl/RunnerEligibilityServiceImpl.java
backend/src/main/java/com/example/campuserrand/service/impl/OrderServiceImpl.java
```

接单资格规则：

- 账号不能被禁用。
- 信用分不能低于 60。
- 不能有投诉中订单。
- 未完成订单不能达到 3 个。
- 最近 7 天接单后取消不能超过 3 次。
- 不能接自己发布的任务。
- 订单必须处于 `PENDING`。

接单成功后：

```text
errand_order.runner_id = 当前跑腿员 id
errand_order.status = ACCEPTED
写入 order_status_log
通知学生和跑腿员
写入 operation_log
```

### 数据库如何配合

主要表：

```text
sys_user
errand_order
order_cancel_record
order_status_log
notification
operation_log
```

接单本身不结算资金；学生的钱在发布时已经被冻结，接单只改变订单归属和状态。

## 十、订单履约状态流转

### 前端如何触发

核心文件：

```text
frontend/src/views/MyOrdersView.vue
frontend/src/components/order/OrderCard.vue
frontend/src/components/order/OrderDetailDrawer.vue
frontend/src/App.vue
frontend/src/api/index.ts
```

接口：

```text
POST /api/orders/{id}/pickup
POST /api/orders/{id}/deliver
POST /api/orders/{id}/complete
POST /api/orders/{id}/status-note
GET /api/orders/{id}/logs
```

当前系统不再使用确认码。流程依靠订单状态、当前登录用户权限、图片凭证、通知和日志记录支撑。

### 后端如何处理

核心文件：

```text
backend/src/main/java/com/example/campuserrand/controller/OrderController.java
backend/src/main/java/com/example/campuserrand/service/impl/OrderServiceImpl.java
```

允许的主要状态路径：

```text
PENDING
  -> ACCEPTED
  -> PICKED_UP
  -> DELIVERED
  -> COMPLETED
```

取消和投诉路径：

```text
PENDING / ACCEPTED -> CANCELED
未完成状态 -> DISPUTED
```

权限规则：

- `PICKED_UP` 和 `DELIVERED` 只能由订单跑腿员操作。
- `COMPLETED` 只能由订单发布学生操作。
- 前端不能直接跳状态，例如不能把 `PENDING` 直接改成 `COMPLETED`。

每次状态变化都会：

1. 更新 `errand_order.status`。
2. 更新 `last_status_time`。
3. 写入 `order_status_log`。
4. 根据状态发送通知。
5. 写入操作日志。

### 数据库如何配合

主要表：

```text
errand_order
order_status_log
notification
operation_log
```

完成订单时还会触发钱包结算，见下一节。

## 十一、确认完成与费用结算

### 前端如何触发

学生在我的任务或订单详情中点击确认完成：

```text
POST /api/orders/{id}/complete
```

前端会弹出确认提示，因为确认后费用会结算给跑腿员。

### 后端如何处理

核心文件：

```text
backend/src/main/java/com/example/campuserrand/service/impl/OrderServiceImpl.java
```

结算流程：

```text
changeStatus(order, COMPLETED)
  -> 校验操作者必须是学生发布者
  -> 更新订单状态为 COMPLETED
  -> settleOrder(order)
  -> 学生 frozen_amount 减少 fee
  -> 跑腿员 wallet_balance 增加 fee
  -> payment_record 更新为 PAID
  -> wallet_transaction 写入 SETTLEMENT
  -> 通知跑腿员收益到账
```

### 数据库如何配合

主要表：

```text
errand_order
sys_user
payment_record
wallet_transaction
order_status_log
notification
operation_log
```

学生发布时扣的是可用余额并增加冻结金额；完成时不是再次扣钱，而是释放冻结金额并把费用加给跑腿员。

## 十二、取消订单、退款与超时

### 前端如何触发

核心文件：

```text
frontend/src/App.vue
frontend/src/components/order/OrderCard.vue
frontend/src/components/order/OrderDetailDrawer.vue
```

接口：

```text
POST /api/orders/{id}/cancel
```

学生或跑腿员点击取消时，前端会要求填写取消原因。

### 后端如何处理

核心文件：

```text
backend/src/main/java/com/example/campuserrand/service/impl/OrderServiceImpl.java
backend/src/main/java/com/example/campuserrand/service/impl/OrderTimeoutTask.java
```

取消规则：

- 学生可以取消 `PENDING` 或 `ACCEPTED` 状态订单。
- 跑腿员只能取消已接单但未取件的订单。
- 已取件或已送达后不能直接取消，需要通过投诉处理。

跑腿员取消已接单订单时，订单会回到 `PENDING`，让其他跑腿员继续接单。

学生取消订单时：

```text
errand_order.status = CANCELED
sys_user.wallet_balance 退回 fee
sys_user.frozen_amount 减少 fee
wallet_transaction 写入 REFUND
payment_record 更新为 REFUNDED
order_cancel_record 记录取消行为
notification 通知相关用户
```

超时任务由定时任务扫描：

- 待接单订单超过截止时间会自动取消并退款。
- 已接单或已取件订单超时会标记异常，并可能扣信用分。

### 数据库如何配合

主要表：

```text
errand_order
sys_user
wallet_transaction
payment_record
order_cancel_record
order_status_log
credit_score_log
notification
operation_log
```

## 十三、钱包充值、提现与流水

### 前端如何触发

核心文件：

```text
frontend/src/views/WalletView.vue
frontend/src/components/dialog/RechargeDialog.vue
frontend/src/components/dialog/WithdrawDialog.vue
frontend/src/components/common/WalletSummaryCard.vue
frontend/src/App.vue
frontend/src/api/index.ts
```

学生钱包显示：

- 可用余额。
- 冻结金额。
- 信用分。
- 钱包充值入口。

跑腿员钱包显示：

- 可提现收益。
- 信用分。
- 申请提现入口。
- 不显示冻结金额。
- 不显示模拟充值。

接口：

```text
POST /api/users/{id}/recharge
POST /api/users/{id}/withdraw
GET /api/users/{id}/wallet-transactions
```

### 后端如何处理

核心文件：

```text
backend/src/main/java/com/example/campuserrand/controller/UserController.java
backend/src/main/java/com/example/campuserrand/dto/RechargeRequest.java
backend/src/main/java/com/example/campuserrand/dto/WithdrawRequest.java
```

充值：

```text
校验金额 > 0
sys_user.wallet_balance 增加
wallet_transaction 写入 RECHARGE
operation_log 写入 USER_RECHARGE
```

提现：

```text
校验当前用户是 RUNNER
校验金额 > 0
校验 wallet_balance 足够
sys_user.wallet_balance 减少
wallet_transaction 写入 WITHDRAW
operation_log 写入 USER_WITHDRAW
```

### 数据库如何配合

主要表：

```text
sys_user
wallet_transaction
operation_log
```

说明：跑腿员是来赚钱和提现的，因此当前前端只保留提现逻辑；冻结金额是学生发布任务时使用的资金状态，不展示在跑腿员钱包里。

## 十四、图片凭证上传与详情预览

### 前端如何触发

核心文件：

```text
frontend/src/components/dialog/DisputeDialog.vue
frontend/src/components/order/OrderDetailDrawer.vue
frontend/src/App.vue
frontend/src/api/index.ts
```

接口：

```text
POST /api/orders/{orderId}/attachments
GET /api/orders/{orderId}/attachments
GET /api/orders/{orderId}/attachments/{attachmentId}/content
```

前端上传文件时使用 `FormData`，字段包括：

```text
type
file
```

详情页打开时会先加载附件记录，再通过后端受控接口读取图片内容。这样可以避免直接暴露本地 `uploads` 路径，也能让图片预览携带 token 权限。

### 后端如何处理

核心文件：

```text
backend/src/main/java/com/example/campuserrand/controller/OrderController.java
backend/src/main/java/com/example/campuserrand/service/impl/OrderAttachmentServiceImpl.java
```

上传规则：

- 当前用户必须登录。
- 用户必须是订单发布者、接单跑腿员或管理员。
- 只允许图片类型：jpg/jpeg/png/webp。
- 图片大小不能超过 5MB。
- 文件保存到配置的上传目录。
- 数据库保存附件记录和受控访问 URL。

预览规则：

- 前端请求附件内容接口。
- 后端再次校验订单访问权限。
- 后端读取文件并返回正确 `Content-Type`。

### 数据库如何配合

主要表：

```text
order_attachment
errand_order
operation_log
```

`order_attachment.file_url` 保存的是后端受控访问地址，例如：

```text
/api/orders/{orderId}/attachments/{attachmentId}/content
```

这也是详情页图片不再直接显示 `FAILED` 的关键：图片内容必须通过带鉴权的后端接口读取。

## 十五、评价

### 前端如何触发

核心文件：

```text
frontend/src/components/dialog/RatingDialog.vue
frontend/src/App.vue
frontend/src/api/index.ts
```

订单完成后，学生或跑腿员可以评价对方：

```text
POST /api/orders/{id}/ratings
GET /api/orders/{id}/ratings
```

### 后端如何处理

核心文件：

```text
backend/src/main/java/com/example/campuserrand/controller/OrderController.java
backend/src/main/java/com/example/campuserrand/dto/RatingRequest.java
backend/src/main/java/com/example/campuserrand/service/impl/OrderServiceImpl.java
```

规则：

- 只有 `COMPLETED` 订单才能评价。
- 评价人必须是订单相关方。
- 每个用户对同一订单只能评价一次。
- 好评可能触发信用分恢复。

### 数据库如何配合

主要表：

```text
rating
errand_order
sys_user
credit_score_log
notification
```

评价本身写入 `rating`；信用分变化由 `credit_score_log` 记录。

## 十六、投诉与管理员处理

### 前端如何触发

核心文件：

```text
frontend/src/components/dialog/DisputeDialog.vue
frontend/src/components/dialog/ResolveDisputeDialog.vue
frontend/src/views/AdminDashboardView.vue
frontend/src/App.vue
frontend/src/api/index.ts
```

普通用户发起投诉：

```text
POST /api/orders/{id}/disputes
GET /api/orders/{id}/disputes
```

管理员查看和处理投诉：

```text
GET /api/admin/disputes
GET /api/admin/disputes/{id}
POST /api/admin/disputes/{id}/resolve
```

用户发起投诉时可以上传图片凭证，前端会先创建投诉，再上传 `DISPUTE_PROOF` 类型附件。

### 后端如何处理

核心文件：

```text
backend/src/main/java/com/example/campuserrand/controller/OrderController.java
backend/src/main/java/com/example/campuserrand/controller/AdminController.java
backend/src/main/java/com/example/campuserrand/service/impl/OrderServiceImpl.java
```

发起投诉流程：

```text
校验订单存在
校验投诉人是订单相关方
校验订单未完成、未取消、未处理完投诉
写入 dispute，状态 PENDING
订单状态改为 DISPUTED
写入 order_status_log
通知管理员
写入 operation_log
```

管理员处理投诉时：

```text
更新 dispute.status
写入 dispute.admin_result
订单状态进入 DISPUTE_RESOLVED
根据处理结果中的责任关键词调整信用分
通知相关用户
写入 operation_log
```

当前信用分规则由 `AdminController.applyCreditChange()` 根据处理结果文本判断：

- 包含“跑腿员责任”：扣跑腿员信用分。
- 包含“学生责任”：扣学生信用分。
- 包含“恶意投诉”：扣投诉发起人信用分。

### 数据库如何配合

主要表：

```text
dispute
errand_order
sys_user
credit_score_log
order_status_log
order_attachment
notification
operation_log
```

管理员投诉详情是聚合数据，通常会同时展示投诉、订单、学生、跑腿员、处理建议和图片凭证。

## 十七、站内通知

### 前端如何触发

核心文件：

```text
frontend/src/views/NotificationCenterView.vue
frontend/src/App.vue
frontend/src/api/index.ts
```

接口：

```text
GET /api/notifications
GET /api/notifications/unread-count
POST /api/notifications/{id}/read
POST /api/notifications/read-all
```

前端在顶部栏和通知中心展示通知，并支持标记已读、全部已读。

### 后端如何处理

核心文件：

```text
backend/src/main/java/com/example/campuserrand/controller/NotificationController.java
backend/src/main/java/com/example/campuserrand/service/impl/NotificationServiceImpl.java
```

通知一般不是用户单独创建，而是在订单、钱包、投诉、信用分等业务动作中由后端自动写入。

例如：

- 订单被接单，通知学生。
- 跑腿员接单成功，通知跑腿员。
- 订单送达，通知学生确认。
- 订单完成，通知跑腿员收益到账。
- 投诉创建，通知管理员。
- 信用分变化，通知用户。

### 数据库如何配合

主要表：

```text
notification
```

核心字段：

```text
user_id
title
content
type
related_type
related_id
is_read
read_at
```

`related_type` 和 `related_id` 让前端可以从通知跳转到相关订单或业务详情。

## 十八、信用分与接单限制

### 前端如何触发

核心文件：

```text
frontend/src/views/WalletView.vue
frontend/src/views/TaskPoolView.vue
frontend/src/api/index.ts
```

前端查询：

```text
GET /api/users/{id}/credit-score-logs
GET /api/runners/me/eligibility
```

钱包页展示信用分和信用分流水；任务大厅用接单资格接口决定是否允许接单。

### 后端如何处理

核心文件：

```text
backend/src/main/java/com/example/campuserrand/service/impl/CreditScoreServiceImpl.java
backend/src/main/java/com/example/campuserrand/service/impl/RunnerEligibilityServiceImpl.java
backend/src/main/java/com/example/campuserrand/service/impl/CreditScoreRecoveryTask.java
```

信用分变化会同步更新：

```text
sys_user.credit_score
credit_score_log
notification
```

跑腿员接单资格会读取信用分、未完成订单、投诉中订单和近期取消记录。

### 数据库如何配合

主要表：

```text
sys_user
credit_score_log
errand_order
order_cancel_record
notification
```

## 十九、后台统计、用户管理与操作日志

### 前端如何触发

核心文件：

```text
frontend/src/views/AdminDashboardView.vue
frontend/src/App.vue
frontend/src/api/index.ts
```

管理员接口：

```text
GET /api/admin/dashboard
GET /api/admin/users
POST /api/admin/users/{id}/status
GET /api/admin/operation-logs
GET /api/admin/statistics/order-trend
GET /api/admin/statistics/task-type
GET /api/admin/statistics/order-status
GET /api/admin/statistics/dispute-status
GET /api/admin/statistics/runner-ranking
GET /api/admin/statistics/wallet-flow
```

前端使用 Element Plus 表格和 ECharts 图表展示：

- 用户数。
- 订单数。
- 待接单。
- 已完成。
- 待处理投诉。
- 超时订单。
- 任务类型分布。
- 订单状态分布。
- 投诉状态分布。
- 跑腿员排行。
- 钱包流水趋势。
- 操作日志。

### 后端如何处理

核心文件：

```text
backend/src/main/java/com/example/campuserrand/controller/AdminController.java
backend/src/main/java/com/example/campuserrand/service/impl/AdminServiceImpl.java
backend/src/main/java/com/example/campuserrand/service/impl/OperationLogServiceImpl.java
```

统计接口主要通过 MyBatis Plus 聚合查询订单、用户、投诉、钱包流水等表。

用户状态接口可以禁用或恢复用户账号，影响用户后续登录、发布任务或接单。

### 数据库如何配合

主要表：

```text
sys_user
errand_order
dispute
wallet_transaction
rating
operation_log
```

后台不是独立业务数据源，而是对业务表进行聚合、过滤和审计展示。

## 二十、公告

### 前端如何触发

核心文件：

```text
frontend/src/views/AdminDashboardView.vue
frontend/src/components/dialog/AnnouncementDialog.vue
frontend/src/api/index.ts
```

接口：

```text
GET /api/admin/announcements
POST /api/admin/announcements
```

管理员可以发布公告，前端在后台公告模块展示。

### 后端如何处理

核心文件：

```text
backend/src/main/java/com/example/campuserrand/controller/AdminController.java
```

后端负责保存公告标题、内容、可见状态和发布时间。

### 数据库如何配合

主要表：

```text
announcement
operation_log
```

## 二十一、个人资料

### 前端如何触发

核心文件：

```text
frontend/src/views/ProfileView.vue
frontend/src/App.vue
frontend/src/api/index.ts
```

接口：

```text
GET /api/users/{id}
PUT /api/users/{id}/profile
```

前端允许用户维护昵称、手机号、学号等基础资料。

### 后端如何处理

核心文件：

```text
backend/src/main/java/com/example/campuserrand/controller/UserController.java
backend/src/main/java/com/example/campuserrand/dto/UserProfileUpdateRequest.java
```

后端更新用户基础信息，并返回最新用户对象。敏感数据展示会结合当前用户权限进行处理。

### 数据库如何配合

主要表：

```text
sys_user
operation_log
```

## 二十二、当前已下线或合并的功能

### 1. 确认码已下线

当前系统不再使用送达确认码或取件码。

相关数据库升级脚本：

```text
database/upgrade-20260608-remove-delivery-confirm-code.sql
database/upgrade-20260608-remove-pickup-code.sql
```

订单完成依靠：

- 登录用户身份。
- 订单状态流转。
- 图片凭证。
- 订单日志。
- 投诉处理。
- 操作日志。

### 2. 文件递送、代排队、其他任务合并为帮个忙

学生端现在只保留：

```text
EXPRESS
FOOD
SHOPPING
HELP
```

`HELP` 用于搬家、代排队、送文件等非固定模板诉求，只填写服务地址和详细诉求。

后端仍兼容旧类型 `DOCUMENT`、`QUEUE`、`OTHER`，主要是为了避免历史数据或旧请求直接异常。

## 二十三、一条完整订单的端到端示例

以学生发布“快递代取”并由跑腿员完成为例：

```text
1. 学生登录
   -> POST /api/auth/login
   -> sys_user 校验账号密码
   -> 返回 token

2. 学生套用快递模板并发布
   -> PublishOrderView 生成订单表单
   -> POST /api/orders
   -> errand_order 插入 PENDING 订单
   -> sys_user 扣余额、加冻结金额
   -> wallet_transaction 写 FREEZE
   -> payment_record 写 FROZEN
   -> order_status_log 写 PENDING

3. 跑腿员进入任务大厅
   -> GET /api/runners/me/eligibility
   -> GET /api/orders?status=PENDING
   -> 前端展示可接单任务

4. 跑腿员接单
   -> POST /api/orders/{id}/accept
   -> errand_order 写 runner_id，状态 ACCEPTED
   -> order_status_log 写 ACCEPTED
   -> notification 通知双方

5. 跑腿员取件、送达
   -> POST /api/orders/{id}/pickup
   -> POST /api/orders/{id}/deliver
   -> errand_order 状态依次变为 PICKED_UP、DELIVERED
   -> order_status_log 记录轨迹
   -> notification 提醒学生

6. 学生确认完成
   -> POST /api/orders/{id}/complete
   -> errand_order 状态 COMPLETED
   -> 学生 frozen_amount 减少
   -> 跑腿员 wallet_balance 增加
   -> payment_record 更新 PAID
   -> wallet_transaction 写 SETTLEMENT
   -> notification 通知收益到账

7. 双方评价或查看详情
   -> GET /api/orders/{id}
   -> GET /api/orders/{id}/logs
   -> GET /api/orders/{id}/attachments
   -> POST /api/orders/{id}/ratings
```

这条链路体现了本项目的核心设计：页面只负责交互，接口负责连接，后端服务负责规则，数据库保存可追踪的业务状态和资金证据。
