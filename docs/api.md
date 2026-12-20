# API 文档（简版）

## 统一返回

```json
{
  "code": 200,
  "message": "success",
  "data": {}
}
```

## 认证

- `POST /api/auth/login`
- `POST /api/auth/register`

## 订单

- `GET /api/orders`：分页查询（支持 `status/requesterId/runnerId/isTimeout/urgent/tag/pickupLocationId/deliveryLocationId/area/locationType`）
- `GET /api/orders/{id}`：订单详情（已加订单可见性权限校验）
- `POST /api/orders`：发布订单
- `POST /api/orders/reward-suggestion`：建议报酬
- `POST /api/orders/{id}/accept`：接单
- `POST /api/orders/{id}/pickup`：标记取件
- `POST /api/orders/{id}/deliver`：标记送达
- `POST /api/orders/{id}/complete`：确认完成
- `POST /api/orders/{id}/cancel`：取消订单（必须传取消原因）
- `POST /api/orders/{id}/ratings` / `GET /api/orders/{id}/ratings`
- `POST /api/orders/{id}/disputes` / `GET /api/orders/{id}/disputes`
- `GET /api/orders/{id}/logs`

`deliver` 请求示例：

```json
{
  "operatorId": 2,
  "remark": "已送达"
}
```

## 订单协作：定位、聊天、顺路加带

### 跑腿员位置

- `POST /api/orders/{orderId}/runner-location`：接单跑腿员上报当前位置。
- `GET /api/orders/{orderId}/runner-location`：订单发布者、接单跑腿员、管理员查看最新位置。

上报请求：

```json
{
  "latitude": 31.230416,
  "longitude": 121.473701,
  "accuracy": 25,
  "source": "BROWSER"
}
```

约束：
- 只有该订单的已接单跑腿员可上报。
- 仅 `ACCEPTED`、`PICKED_UP`、`DELIVERED` 状态允许上报和展示。
- 每个订单只保留一条最新位置记录。
- 前端通过 `VITE_AMAP_KEY` 接入高德地图；未配置时自动展示模拟校园地图和坐标信息面板。

### 订单聊天

- `GET /api/orders/{orderId}/messages?page=1&size=20&afterId=`：分页或增量拉取订单消息。
- `POST /api/orders/{orderId}/messages`：发送文本或快捷消息。
- `POST /api/orders/{orderId}/messages/read`：将当前用户收到的该订单消息标记为已读。

发送请求：

```json
{
  "content": "我快到了",
  "messageType": "QUICK"
}
```

约束：
- 订单接单后才开放聊天。
- 只有订单发布者和接单跑腿员可发送消息。
- 管理员、发布者、接单跑腿员可查看消息。
- `messageType` 支持 `TEXT`、`QUICK`；`SYSTEM` 由后端业务动作自动生成。

### 顺路加带

- `GET /api/orders/{orderId}/add-ons`：查看该订单加带请求。
- `POST /api/orders/{orderId}/add-ons`：学生发起顺路加带请求。
- `POST /api/orders/{orderId}/add-ons/{addOnId}/handle`：跑腿员接受/拒绝，学生可取消待处理请求。

发起请求：

```json
{
  "title": "同一食堂再带一杯奶茶",
  "content": "少冰三分糖，若排队太久可取消",
  "pickupAddress": "第一食堂",
  "deliveryAddress": "东区宿舍",
  "extraFee": 3
}
```

处理请求：

```json
{
  "action": "ACCEPTED",
  "remark": "顺路可以带"
}
```

费用规则：
- 学生发起时只提交建议追加费用，不立即扣费。
- 跑腿员接受时后端校验学生钱包余额，余额足够才追加冻结费用。
- 接受后订单总费用增加，完成订单时追加费用随原订单费用一起结算给跑腿员。
- 拒绝或取消不会扣费。
- 接受、拒绝、取消都会生成订单内系统消息。

## 订单附件（图片凭证）

- `POST /api/orders/{orderId}/attachments`（`type` + multipart file）
- `GET /api/orders/{orderId}/attachments`
- `GET /api/orders/{orderId}/attachments/{attachmentId}/content`

附件类型：
- `PUBLISH_PROOF`
- `PICKUP_PROOF`
- `DELIVERY_PROOF`
- `DISPUTE_PROOF`

## 用户、钱包、信用分

- `GET /api/users/{id}`
- `PUT /api/users/{id}/profile`
- `POST /api/users/{id}/recharge`
- `GET /api/users/{id}/wallet-transactions`
- `GET /api/users/{id}/credit-score-logs`

## 常用地址

- `GET /api/addresses`
- `POST /api/addresses`
- `PUT /api/addresses/{id}`
- `DELETE /api/addresses/{id}`
- `POST /api/addresses/{id}/default`

## 校园地点

- 用户侧：`GET /api/locations`、`GET /api/locations/enabled`
- 管理员侧：
  - `GET /api/admin/locations`
  - `POST /api/admin/locations`
  - `PUT /api/admin/locations/{id}`
  - `DELETE /api/admin/locations/{id}`
  - `POST /api/admin/locations/{id}/enable`
  - `POST /api/admin/locations/{id}/disable`

## 消息通知

- `GET /api/notifications`
- `GET /api/notifications/unread-count`
- `POST /api/notifications/{id}/read`
- `POST /api/notifications/read-all`

## 跑腿员资格

- `GET /api/runners/me/eligibility`

## 管理员

- `GET /api/admin/dashboard`
- `GET /api/admin/users`
- `POST /api/admin/users/{id}/status`
- `GET /api/admin/disputes`
- `GET /api/admin/disputes/{id}`
- `POST /api/admin/disputes/{id}/resolve`
- `GET /api/admin/announcements`
- `POST /api/admin/announcements`

## Add-on Navigation Coordinates

`POST /api/orders/{orderId}/add-ons` now supports navigation-safe add-on locations:

```json
{
  "title": "Add one drink",
  "content": "One milk tea",
  "pickupAddress": "Main canteen",
  "pickupLatitude": 28.745100,
  "pickupLongitude": 115.861200,
  "deliveryAddress": "Building 8",
  "deliveryLatitude": 28.743700,
  "deliveryLongitude": 115.862100,
  "flexibleRoute": false
}
```

- `flexibleRoute=true`: runner may arrange the add-on along the way; fixed coordinates are optional.
- `flexibleRoute=false`: pickup and delivery must both include coordinates, and at least one endpoint must match the main order pickup or delivery endpoint.
- `extraFee` is calculated by the backend; clients must not decide the final add-on fee.

统计接口：
- `GET /api/admin/statistics/order-trend?days=7`
- `GET /api/admin/statistics/task-type`
- `GET /api/admin/statistics/order-status`
- `GET /api/admin/statistics/dispute-status`
- `GET /api/admin/statistics/runner-ranking?limit=5`
- `GET /api/admin/statistics/wallet-flow?days=7`

审计接口：
- `GET /api/admin/operation-logs`

## 权限与敏感信息约束

- 管理员接口要求 `X-User-Id` 对应管理员。
- 订单附件访问必须是订单相关方或管理员。
- 手机号、学号在用户信息场景默认脱敏展示。
