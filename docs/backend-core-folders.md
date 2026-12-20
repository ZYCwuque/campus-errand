# 后端核心文件夹讲解

本文说明 `campus-errand/backend` 后端项目中各个核心文件夹的职责、代表文件、当前业务含义，以及一次请求在后端内部如何流转。

## 一、当前后端概况

本项目后端是一个 Spring Boot 3 + MyBatis Plus + MySQL 项目，主要负责校园跑腿系统的接口、鉴权、订单流转、钱包结算、投诉评价、附件凭证、后台统计和基础数据维护。

当前系统的主要业务角色是：

- 学生：发布任务、管理常用地址、确认完成、充值、评价和投诉。
- 跑腿员：浏览任务大厅、接单、上传取送凭证、发送状态备注、查看收益并提现。
- 管理员：查看后台统计、管理用户、处理投诉、维护校园地点、查看操作日志。

当前学生可发布的任务类型是：

- `EXPRESS`：快递代取。
- `FOOD`：食堂代买。
- `SHOPPING`：代买采购。
- `HELP`：帮个忙，用于搬家、代排队、送文件等非固定模板诉求。

说明：历史类型 `DOCUMENT`、`QUEUE`、`OTHER` 已在前端合并为 `HELP`。后端费用建议仍兼容这些旧类型，避免旧数据或旧请求直接报错。

## 二、后端整体链路

一次普通接口请求可以理解为：

```text
前端请求
  -> JwtAuthFilter 校验 token
  -> controller 接收接口
  -> dto 承载请求参数并做基础校验
  -> service 定义业务能力
  -> service.impl 执行业务规则
  -> mapper 操作数据库
  -> entity 映射数据库表
  -> vo / ApiResponse 返回给前端
```

每层的简单分工：

- `security`：判断当前登录用户是谁。
- `controller`：定义接口地址，接收请求，调用业务层。
- `dto`：约束前端传入的数据格式。
- `service`：声明系统有哪些业务能力。
- `service.impl`：真正实现业务规则。
- `mapper`：访问数据库。
- `entity`：对应数据库表结构。
- `vo`：整理返回给前端展示的数据。
- `common`：统一响应格式和异常处理。
- `config`：跨域、分页、密码加密等全局配置。
- `util`：通用工具方法。

## 三、顶层重要文件

### 1. `pom.xml`

位置：

```text
backend/pom.xml
```

作用：

`pom.xml` 是 Maven 配置文件，用于声明 Java 版本、Spring Boot 版本、依赖库和编译方式。

当前主要依赖包括：

- `spring-boot-starter-web`：提供 REST API 能力。
- `spring-boot-starter-validation`：提供 `@NotBlank`、`@Size` 等参数校验。
- `mybatis-plus-spring-boot3-starter`：简化数据库 CRUD 和分页。
- `mysql-connector-j`：连接 MySQL。
- `jjwt`：生成和解析 JWT。
- `spring-security-crypto`：提供 BCrypt 密码加密。
- `springdoc-openapi`：生成 Swagger/OpenAPI 文档。
- `lombok`：减少 getter/setter 等模板代码。

### 2. `application.yml`

位置：

```text
backend/src/main/resources/application.yml
```

作用：

这是后端运行配置文件，当前包含：

- 服务端口：`8080`。
- 数据库连接配置。
- 文件上传大小限制。
- MyBatis Plus 逻辑删除和映射配置。
- Swagger/OpenAPI 访问配置。
- JWT 密钥和过期时间。
- 订单超时扫描定时任务配置。
- 信用分恢复定时任务配置。
- 订单附件上传目录。

这类配置放在 yml 中，是为了避免把环境相关信息写死在 Java 代码里。

### 3. `CampusErrandApplication.java`

位置：

```text
backend/src/main/java/com/example/campuserrand/CampusErrandApplication.java
```

作用：

这是 Spring Boot 启动入口。

关键注解：

- `@SpringBootApplication`：启动 Spring Boot 自动配置。
- `@MapperScan("com.example.campuserrand.mapper")`：扫描 MyBatis Plus mapper。
- `@EnableScheduling`：开启定时任务，比如订单超时扫描和信用分恢复。

## 四、核心文件夹说明

## 1. `common`：公共响应和异常处理

位置：

```text
backend/src/main/java/com/example/campuserrand/common
```

主要文件：

- `ApiResponse.java`
- `BusinessException.java`
- `GlobalExceptionHandler.java`

这个文件夹放全项目通用的基础能力。

`ApiResponse` 统一接口返回格式：

```json
{
  "code": 200,
  "message": "success",
  "data": {}
}
```

`BusinessException` 表示业务错误，例如：

- 用户名或密码错误。
- 余额不足。
- 可提现余额不足。
- 当前用户无权操作该订单。
- 订单状态不允许流转。
- 跑腿员不满足接单条件。

`GlobalExceptionHandler` 负责捕获异常并统一返回给前端。这样 controller 和 service 可以直接抛出业务异常，不需要每个接口重复写 try/catch。

## 2. `config`：全局配置

位置：

```text
backend/src/main/java/com/example/campuserrand/config
```

主要文件：

- `CorsConfig.java`
- `MybatisPlusConfig.java`
- `SecurityBeansConfig.java`

职责：

- `CorsConfig`：允许前端开发服务器跨域访问后端 `/api/**`。
- `MybatisPlusConfig`：配置 MyBatis Plus 分页插件，支持订单、用户、日志等分页查询。
- `SecurityBeansConfig`：提供 BCrypt 密码加密器，注册时加密密码，登录时校验密码。

## 3. `security`：JWT 登录鉴权

位置：

```text
backend/src/main/java/com/example/campuserrand/security
```

主要文件：

- `JwtTokenService.java`
- `JwtAuthFilter.java`
- `CurrentUserContext.java`

职责：

`JwtTokenService` 负责生成和解析 JWT token。

`JwtAuthFilter` 拦截 `/api/**` 请求，从请求头中读取：

```text
Authorization: Bearer xxxxx
```

然后校验 token，解析出当前用户 id。

`CurrentUserContext` 提供当前请求中的登录用户 id。controller 和 service 通过它获取真实登录身份，而不是盲目信任前端传入的 `userId`。

这对本项目很重要：例如发布订单、提现、充值、取消订单，都必须以 token 中的用户为准。

## 4. `controller`：接口入口层

位置：

```text
backend/src/main/java/com/example/campuserrand/controller
```

主要文件：

- `AuthController.java`
- `OrderController.java`
- `UserController.java`
- `RunnerController.java`
- `AdminController.java`
- `NotificationController.java`
- `CommonAddressController.java`
- `CampusLocationController.java`
- `AdminLocationController.java`

职责：

controller 是前端真正访问的接口入口，负责定义 URL、接收参数、调用 service、包装响应。

当前重点接口包括：

- `POST /api/auth/login`：登录。
- `POST /api/auth/register`：注册。
- `GET /api/orders`：分页查询订单。
- `POST /api/orders`：学生发布订单。
- `POST /api/orders/{id}/accept`：跑腿员接单。
- `POST /api/orders/{id}/pickup`：跑腿员标记已取件。
- `POST /api/orders/{id}/deliver`：跑腿员标记已送达。
- `POST /api/orders/{id}/complete`：学生确认完成并结算。
- `POST /api/orders/{id}/cancel`：取消订单。
- `POST /api/orders/{id}/status-note`：跑腿员发送轻量状态备注。
- `POST /api/orders/{id}/attachments`：上传订单图片凭证。
- `GET /api/orders/attachments/content`：鉴权读取附件图片内容。
- `POST /api/orders/reward-suggestion`：计算系统建议报酬。
- `POST /api/users/{id}/recharge`：学生充值。
- `POST /api/users/{id}/withdraw`：跑腿员提现。
- `GET /api/runners/me/eligibility`：查询跑腿员接单资格。
- `GET /api/admin/statistics/*`：后台统计图表。

controller 不负责复杂业务判断，复杂规则放在 service.impl 中。

## 5. `dto`：请求参数对象

位置：

```text
backend/src/main/java/com/example/campuserrand/dto
```

主要文件：

- `LoginRequest.java`
- `RegisterRequest.java`
- `OrderCreateRequest.java`
- `OrderActionRequest.java`
- `RatingRequest.java`
- `DisputeRequest.java`
- `RechargeRequest.java`
- `WithdrawRequest.java`
- `CommonAddressRequest.java`
- `RewardSuggestionRequest.java`
- `UserProfileUpdateRequest.java`

DTO 表示前端传给后端的数据。

例如 `OrderCreateRequest` 约束发布订单参数：

- `type`：任务类型，如 `EXPRESS`、`FOOD`、`SHOPPING`、`HELP`。
- `title`：任务标题。
- `pickupAddress` / `deliveryAddress`：地址字段。
- `itemDesc`：物品说明或详细诉求。
- `fee`：跑腿费用，限制在 1 到 200 元。
- `estimatedMinutes`：预计耗时，限制在 5 到 240 分钟。
- `deadline`：截止时间，不能早于当前时间。

注意：`HELP` 类型在前端只让学生填写“服务地址”，但为了兼容后端现有订单表结构，前端会把服务地址同步到 `pickupAddress` 和 `deliveryAddress` 两个字段。

`WithdrawRequest` 是当前新增的跑腿员提现请求，只包含提现金额，并要求金额大于 0。

## 6. `service`：业务接口层

位置：

```text
backend/src/main/java/com/example/campuserrand/service
```

主要文件：

- `AuthService.java`
- `OrderService.java`
- `AdminService.java`
- `CampusLocationService.java`
- `CommonAddressService.java`
- `CreditScoreService.java`
- `NotificationService.java`
- `OperationLogService.java`
- `OrderAttachmentService.java`
- `RunnerEligibilityService.java`

service 定义“系统能做什么”，但不写具体实现。

例如 `OrderService` 定义：

- 分页查询任务。
- 查询任务详情。
- 发布任务。
- 跑腿员接单。
- 订单状态流转。
- 取消订单。
- 评价和投诉。
- 超时处理。
- 系统建议报酬计算。

这样 controller 只依赖接口，不直接依赖具体实现，代码边界更清楚。

## 7. `service/impl`：业务实现层

位置：

```text
backend/src/main/java/com/example/campuserrand/service/impl
```

主要文件：

- `AuthServiceImpl.java`
- `OrderServiceImpl.java`
- `AdminServiceImpl.java`
- `CampusLocationServiceImpl.java`
- `CommonAddressServiceImpl.java`
- `CreditScoreServiceImpl.java`
- `NotificationServiceImpl.java`
- `OperationLogServiceImpl.java`
- `OrderAttachmentServiceImpl.java`
- `RunnerEligibilityServiceImpl.java`
- `OrderTimeoutTask.java`
- `CreditScoreRecoveryTask.java`

这是后端业务最核心的文件夹。

### `AuthServiceImpl`

负责：

- 登录时查询用户。
- 校验 BCrypt 密码。
- 生成 JWT token。
- 注册用户。
- 新注册学生默认有演示余额，新注册跑腿员默认余额为 0。
- 写登录操作日志。

### `OrderServiceImpl`

负责订单主流程：

- 发布任务时冻结学生钱包金额。
- 跑腿员接单前校验资格。
- 标记取件、送达、完成。
- 完成订单时释放学生冻结金额，并把跑腿费结算给跑腿员。
- 取消订单时按状态处理退款、信用分和通知。
- 评价、投诉、投诉处理联动信用分。
- 生成订单状态日志和通知。
- 计算系统建议报酬。

当前任务类型建议报酬逻辑包含：

- 快递代取：基础价上增加快递补贴。
- 食堂代买：基础价上增加代买补贴。
- 代买采购：基础价上增加采购补贴。
- 帮个忙：按基础价和耗时、加急、标签计算。

### `RunnerEligibilityServiceImpl`

负责跑腿员接单资格判断：

- 必须是跑腿员角色。
- 账号不能被禁用。
- 信用分不能过低。
- 不能存在投诉中订单。
- 未完成订单数量不能超过限制。
- 近期接单后取消次数不能过多。
- 不能接自己发布的任务。

### `OrderAttachmentServiceImpl`

负责订单图片凭证：

- 校验上传文件类型和大小。
- 校验用户是否有权限上传或查看附件。
- 把图片保存到 `uploads/order-attachments`。
- 将附件记录写入数据库。
- 前端查看详情图片时，通过后端接口读取文件内容，而不是直接暴露服务器文件路径。

### 定时任务

`OrderTimeoutTask`：定时扫描超时订单。

`CreditScoreRecoveryTask`：定时恢复低于 100 的信用分。

## 8. `mapper`：数据库访问层

位置：

```text
backend/src/main/java/com/example/campuserrand/mapper
```

主要文件：

- `SysUserMapper.java`
- `ErrandOrderMapper.java`
- `NotificationMapper.java`
- `CampusLocationMapper.java`
- `CommonAddressMapper.java`
- `PaymentRecordMapper.java`
- `WalletTransactionMapper.java`
- `RatingMapper.java`
- `DisputeMapper.java`
- `OperationLogMapper.java`
- `OrderStatusLogMapper.java`
- `OrderAttachmentMapper.java`
- `OrderCancelRecordMapper.java`
- `CreditScoreLogMapper.java`
- `AnnouncementMapper.java`

mapper 是数据库访问接口，通常一个 mapper 对应一张表。

本项目使用 MyBatis Plus，mapper 继承 `BaseMapper` 后自动拥有：

- `selectById`
- `selectOne`
- `selectList`
- `selectCount`
- `insert`
- `updateById`
- `deleteById`

复杂查询可以通过 `LambdaQueryWrapper`、`QueryWrapper` 或分页插件实现。

## 9. `entity`：数据库实体

位置：

```text
backend/src/main/java/com/example/campuserrand/entity
```

主要文件：

- `BaseEntity.java`
- `SysUser.java`
- `ErrandOrder.java`
- `CampusLocation.java`
- `CommonAddress.java`
- `Notification.java`
- `PaymentRecord.java`
- `WalletTransaction.java`
- `Rating.java`
- `Dispute.java`
- `OperationLog.java`
- `OrderStatusLog.java`
- `OrderAttachment.java`
- `OrderCancelRecord.java`
- `CreditScoreLog.java`
- `Announcement.java`

entity 是数据库表对应的 Java 类。

关键实体含义：

- `SysUser`：用户，包含角色、钱包余额、冻结金额、信用分。
- `ErrandOrder`：订单，包含任务类型、标题、取送地址、服务地址兼容字段、费用、状态、截止时间等。
- `WalletTransaction`：钱包流水，类型包括充值、冻结、退款、结算、提现等。
- `PaymentRecord`：支付记录，记录订单资金冻结、支付、退款等。
- `OrderAttachment`：订单附件图片记录。
- `OrderStatusLog`：订单状态轨迹和跑腿员状态备注。
- `OrderCancelRecord`：取消订单记录。
- `CreditScoreLog`：信用分变化记录。
- `CampusLocation`：校园地点基础数据。
- `CommonAddress`：学生保存的常用地址。

`BaseEntity` 是公共父类，放 id、创建时间、更新时间、逻辑删除等字段。

## 10. `vo`：返回给前端的数据对象

位置：

```text
backend/src/main/java/com/example/campuserrand/vo
```

主要文件：

- `LoginVO.java`
- `RewardSuggestionVO.java`
- `RunnerEligibilityVO.java`
- `DisputeDetailVO.java`

VO 表示后端专门返回给前端展示的数据。

例如：

- `LoginVO`：登录成功后返回用户信息和 token。
- `RewardSuggestionVO`：返回建议报酬、基础报酬、明细说明。
- `RunnerEligibilityVO`：返回跑腿员是否可接单，以及不可接单原因。
- `DisputeDetailVO`：管理员查看投诉详情时返回投诉、订单、双方用户、处理建议和附件。

## 11. `util`：工具类

位置：

```text
backend/src/main/java/com/example/campuserrand/util
```

主要文件：

- `SensitiveDataMaskUtil.java`

职责：

对手机号、学号等敏感信息脱敏。

例如订单列表或详情中，如果当前用户不是订单相关方，也不是管理员，就不能看到完整手机号和学号。

## 12. `resources`：运行配置资源

位置：

```text
backend/src/main/resources
```

当前主要文件：

- `application.yml`

这个目录放运行配置。项目当前主要依赖 MyBatis Plus 的通用 CRUD，没有额外 XML mapper 文件。

## 13. `test`：测试代码

位置：

```text
backend/src/test/java
```

当前测试覆盖：

- 登录注册相关测试。
- 订单权限相关测试。
- 订单附件上传和读取相关测试。
- 确认码字段下线后的回归测试。

这些测试用于保证核心业务规则不会被后续修改破坏。

## 14. `uploads`：订单附件存储目录

位置：

```text
backend/uploads
```

职责：

保存订单附件和图片凭证。

典型流程：

```text
前端选择图片
  -> OrderController 接收 MultipartFile
  -> OrderAttachmentServiceImpl 校验权限、类型、大小
  -> 保存到 uploads/order-attachments
  -> 写入 order_attachment 表
  -> 查看详情时通过后端鉴权接口读取图片
```

## 五、几个典型请求流转

### 1. 登录

```text
1. 前端 POST /api/auth/login
2. AuthController 接收 LoginRequest
3. AuthServiceImpl 查询用户并校验 BCrypt 密码
4. JwtTokenService 生成 token
5. OperationLogService 记录登录日志
6. 返回 LoginVO
```

### 2. 学生发布任务

```text
1. 前端 POST /api/orders，携带 Authorization token
2. JwtAuthFilter 解析当前用户 id
3. OrderController.create() 使用 token 中的用户作为 requesterId
4. OrderCreateRequest 做基础参数校验
5. OrderServiceImpl.createOrder() 校验学生身份、余额、金额、时间
6. 写入 errand_order
7. 扣减学生 walletBalance，增加 frozenAmount
8. 写入 wallet_transaction、payment_record、order_status_log、notification、operation_log
9. 返回创建后的订单
```

说明：`HELP` 类型前端只填写“服务地址”，但提交时会把服务地址同步到取件地址和送达地址字段，以兼容当前数据库结构。

### 3. 跑腿员接单

```text
1. 前端 POST /api/orders/{id}/accept
2. OrderController 接收 OrderActionRequest
3. OrderServiceImpl 查询订单和操作者
4. RunnerEligibilityServiceImpl 校验接单资格
5. 修改订单状态为 ACCEPTED，并写入 runnerId
6. 写订单状态日志、通知和操作日志
```

### 4. 学生确认完成并结算

```text
1. 前端 POST /api/orders/{id}/complete
2. OrderServiceImpl 校验订单状态和学生身份
3. 学生 frozenAmount 减少
4. 跑腿员 walletBalance 增加
5. 写入结算流水 SETTLEMENT
6. 写入支付记录、通知、状态日志
```

### 5. 跑腿员提现

```text
1. 前端 POST /api/users/{id}/withdraw
2. UserController 使用 token 校验只能当前账号提现
3. 校验用户角色必须是 RUNNER
4. 校验可提现余额足够
5. 扣减 walletBalance
6. 写入 wallet_transaction，类型为 WITHDRAW
7. 写操作日志 USER_WITHDRAW
```

### 6. 查看订单图片凭证

```text
1. 前端打开订单详情
2. 先请求附件记录
3. 再通过后端附件内容接口读取图片
4. OrderAttachmentServiceImpl 校验当前用户是否有权查看
5. 返回图片 blob 给前端预览
```

这样可以避免直接暴露服务器本地文件路径，也能避免无关用户查看订单图片。

## 六、当前业务中特别重要的规则

### 1. 后端不信任前端传入的用户 id

例如发布任务、充值、提现、接单，后端都会以 JWT token 解析出的用户为准。

### 2. 学生和跑腿员钱包含义不同

学生钱包：

- 可以充值。
- 发布任务时冻结费用。
- 取消时退款。

跑腿员收益账户：

- 完成订单后获得结算。
- 可以提现。
- 不展示冻结金额。

### 3. 确认码已下线

当前系统不再使用送达确认码。完成、送达、凭证、投诉等流程依靠订单状态、附件凭证、通知和日志支撑。

### 4. `HELP` 是通用帮忙类型

除快递代取、食堂代买、代买采购之外的诉求统一用 `HELP`。

例如：

- 搬东西。
- 代排队。
- 送文件。
- 校内临时帮忙。

前端只要求填写服务地址和详细诉求，后端仍使用现有订单表字段保存。

## 七、答辩时可以这样概括

```text
后端采用 Spring Boot 分层架构。

security 负责 JWT 鉴权；
controller 负责接口入口；
dto 负责请求参数校验；
service 定义业务能力；
service.impl 实现订单、钱包、投诉、通知、信用分等核心业务；
mapper 通过 MyBatis Plus 操作数据库；
entity 映射数据库表；
vo 封装返回给前端的数据；
common 统一响应和异常处理；
config 负责跨域、分页、密码加密等全局配置。

订单流程不是简单修改状态，而是会联动钱包冻结/结算、状态日志、通知、操作日志、信用分和投诉处理。
```

## 八、最重要的理解

后端最核心的链路是：

```text
controller -> service.impl -> mapper -> entity
```

辅助层负责把这条链路变得安全、稳定、清晰：

- `security` 保证知道当前用户是谁。
- `dto` 保证请求参数合法。
- `common` 保证错误和成功响应格式统一。
- `vo` 保证返回给前端的数据干净。
- `config` 保证跨域、分页、密码加密等基础能力可用。
- `util` 提供通用工具。

理解这条链路，就基本理解了整个后端项目的组织方式。
