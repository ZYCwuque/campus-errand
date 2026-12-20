# 校园跑腿代取系统（前端）

技术栈：`Vue 3 + TypeScript + Element Plus + Vite`

## 启动方式

```bash
npm install
npm run dev
```

默认前端地址：`http://localhost:5173`  
默认后端接口基地址：`http://localhost:8080/api`（见 `src/api/index.ts`）

## 页面结构

- `登录/注册`：`LoginView.vue`
- `首页工作台`：`HomeView.vue`
- `发布任务（分步骤）`：`PublishOrderView.vue`
- `任务大厅`：`TaskPoolView.vue`
- `我的任务（卡片进度）`：`MyOrdersView.vue`
- `消息中心（站内通知）`：`NotificationCenterView.vue`
- `我的钱包（流水 + 信用分记录）`：`WalletView.vue`
- `个人信息`：`ProfileView.vue`
- `管理员后台（Tabs）`：`AdminDashboardView.vue`

## 三个演示账号

- 学生：`student / 123456`
- 跑腿员：`runner / 123456`
- 管理员：`admin / 123456`

## 关键交互说明

1. 订单状态展示统一使用 `OrderStatusTag` + `utils/orderStatus.ts`
2. 金额展示统一使用 `formatMoney`，时间展示统一使用 `formatDate`
3. 订单详情统一为右侧抽屉 `OrderDetailDrawer.vue`
4. 投诉、评价、充值、处理投诉、发布公告均为独立弹窗组件
5. 顶部消息入口展示未读数，支持分页、单条已读、全部已读、关联订单跳转

## 回归测试清单（建议每次迭代后执行）

1. 登录/注册可用（学生、跑腿员、管理员）
2. 学生可发布任务并冻结费用
3. 跑腿员可在任务大厅接单
4. 订单流转可用：取消、取件、送达、确认完成
5. 评价与投诉流程可用
6. 钱包充值、流水、信用分记录可用
7. 管理员投诉处理、公告发布、用户启用/禁用可用
8. `npm run build` 通过

## 目录概览

```text
src
├─ api
├─ components
│  ├─ common
│  ├─ dialog
│  ├─ layout
│  └─ order
├─ composables
├─ utils
└─ views
```
