# 前端核心文件夹讲解

本文用于说明 `campus-errand/frontend` 前端项目中各个核心文件夹分别放什么、有什么用、当前有哪些关键文件，以及页面和接口之间如何协同工作。

## 一、前端整体概况

本项目前端是 Vue 3 + TypeScript + Vite + Element Plus 项目。

它主要负责：

- 登录注册和演示账号入口。
- 按学生、跑腿员、管理员三种角色展示不同页面。
- 学生发布任务、管理常用地址、查看自己的任务。
- 跑腿员浏览任务大厅、接单、处理订单、查看收益并提现。
- 管理员查看后台统计、处理投诉、管理用户和校园地点。
- 上传和预览订单图片凭证。
- 与 Spring Boot 后端通过 `/api/**` 接口交互。

前端整体链路可以理解为：

```text
main.ts
  -> App.vue
  -> views 页面组件
  -> components 通用组件
  -> composables 组合式状态/动作
  -> api/index.ts 请求后端
  -> utils 工具和静态配置
```

## 二、前端顶层文件

### 1. `package.json`

位置：

```text
frontend/package.json
```

作用：

定义前端项目依赖和脚本。

主要脚本：

- `npm run dev`：启动 Vite 开发服务器。
- `npm run build`：执行 `vue-tsc -b` 类型检查并打包生产文件。
- `npm run preview`：预览打包后的产物。

主要依赖：

- `vue`：前端框架。
- `element-plus`：UI 组件库。
- `@element-plus/icons-vue`：图标库。
- `axios`：请求后端接口。
- `pinia`：状态管理能力。
- `echarts`：后台统计图表。
- `vite`：开发服务器和构建工具。
- `typescript` / `vue-tsc`：类型检查。

### 2. `index.html`

位置：

```text
frontend/index.html
```

作用：

这是 Vite 的 HTML 入口，页面中会有一个挂载点：

```html
<div id="app"></div>
```

Vue 应用最终会挂载到这里。

### 3. `vite.config.ts`

位置：

```text
frontend/vite.config.ts
```

作用：

配置 Vite 和 Vue 插件。当前项目主要使用默认 Vue 插件能力。

### 4. `tsconfig*.json`

位置：

```text
frontend/tsconfig.json
frontend/tsconfig.app.json
frontend/tsconfig.node.json
```

作用：

配置 TypeScript 类型检查规则。当前项目开启了较严格的检查，例如未使用变量会导致构建失败。

### 5. `.env.example`

位置：

```text
frontend/.env.example
```

作用：

给出前端环境变量示例。项目通过 `VITE_API_BASE_URL` 配置后端接口地址，不配置时默认请求：

```text
http://localhost:8080/api
```

## 三、`src` 顶层文件

## 1. `main.ts`：前端启动入口

位置：

```text
frontend/src/main.ts
```

作用：

创建 Vue 应用，注册 Pinia 和 Element Plus，然后挂载根组件。

当前逻辑：

```text
createApp(App)
  -> use(createPinia())
  -> use(ElementPlus)
  -> mount('#app')
```

它的意义是：整个前端应用从这里启动。

## 2. `App.vue`：全局壳层和业务中枢

位置：

```text
frontend/src/App.vue
```

作用：

`App.vue` 是当前前端最核心的组件，负责全局状态、页面切换、数据加载和业务动作连接。

它主要做这些事：

- 保存当前登录用户 `currentUser`。
- 保存当前页面 `activeView`。
- 控制学生、跑腿员、管理员看到不同菜单和页面。
- 统一加载订单、钱包流水、通知、投诉、后台统计、校园地点等数据。
- 连接发布订单、接单、取消、取件、送达、完成、评价、投诉、充值、提现等动作。
- 挂载各种弹窗组件。

可以把它理解成前端的“应用控制中心”。

当前 `App.vue` 里比较重要的规则：

- 学生首页快捷入口包括快递代取、食堂代买、代买采购、我的任务、钱包充值。
- 跑腿员钱包入口叫收益提现，不再显示模拟充值。
- 学生发布任务成功后进入我的任务。
- `HELP` 类型的帮个忙任务会使用服务地址兼容后端取/送地址字段。
- 订单附件上传成功后再刷新订单详情。

## 3. `style.css`：全局样式

位置：

```text
frontend/src/style.css
```

作用：

保存全局 CSS 样式。

覆盖范围包括：

- 登录页布局和调度看板。
- 侧边栏、顶栏、工作区布局。
- 首页卡片、快捷入口、待办提醒。
- 发布任务表单、模板卡片、费用冻结卡片。
- 任务大厅工具栏、订单卡片、路线展示。
- 钱包页、信用分、流水表格。
- 管理后台统计图表和表格。
- 抽屉、弹窗、空状态、响应式布局。

注意：当前项目没有为每个组件单独写 scoped CSS，大量页面样式集中在 `style.css` 中。

## 四、`api`：接口请求和类型

位置：

```text
frontend/src/api
```

主要文件：

- `index.ts`
- `types.ts`

### `api/index.ts`

这是前端请求后端的统一出口。

它负责：

- 创建 axios 实例。
- 设置后端基础地址。
- 自动读取 localStorage 中的 token。
- 给请求加上 `Authorization: Bearer token`。
- 解包后端 `ApiResponse`。
- 集中导出所有业务接口函数。

当前重要接口函数包括：

- `login` / `register`：登录注册。
- `fetchUser` / `updateProfile`：用户信息。
- `rechargeWallet`：学生充值。
- `withdrawWallet`：跑腿员提现。
- `fetchWalletTransactions`：钱包流水。
- `fetchOrders` / `createOrder`：订单列表和发布。
- `acceptOrder` / `pickupOrder` / `deliverOrder` / `completeOrder`：订单状态流转。
- `cancelOrder`：取消订单。
- `rateOrder`：评价。
- `disputeOrder` / `resolveDispute`：投诉和处理。
- `fetchRewardSuggestion`：系统建议报酬。
- `uploadOrderAttachment` / `fetchOrderAttachmentContent`：订单附件上传和鉴权读取。
- `fetchCommonAddresses`：常用地址。
- `fetchEnabledLocations` / `fetchAdminLocations`：校园地点。
- `fetchRunnerEligibility`：跑腿员接单资格。
- `fetchDashboard` 和各种统计接口：后台图表数据。

### `api/types.ts`

这里放前后端交互用到的 TypeScript 类型。

典型类型：

- `LoginUser`：登录用户信息。
- `ErrandOrder`：订单数据。
- `OrderCreatePayload`：发布订单参数。
- `WalletTransaction`：钱包流水。
- `CreditScoreLog`：信用分记录。
- `CommonAddress`：常用地址。
- `CampusLocation`：校园地点。
- `Dispute` / `DisputeDetail`：投诉数据。
- `NotificationItem`：通知消息。
- `Dashboard`：后台总览统计。
- `RunnerEligibility`：跑腿员资格结果。

它的意义是：让前端写接口、组件 props、表单数据时有类型提示和类型检查。

## 五、`assets`：静态资源

位置：

```text
frontend/src/assets
```

当前文件：

- `hero.png`
- `vite.svg`
- `vue.svg`

作用：

这里放图片、图标等静态资源。当前项目主要 UI 依赖 CSS 和 Element Plus 图标，图片资源使用较少。

## 六、`components`：可复用组件

位置：

```text
frontend/src/components
```

这个目录放跨页面复用的组件，不直接承担完整页面职责。

## 1. `components/common`：通用小组件

位置：

```text
frontend/src/components/common
```

主要文件：

- `PageHeader.vue`
- `SummaryCard.vue`
- `WalletSummaryCard.vue`
- `EmptyState.vue`

职责：

`PageHeader`：统一页面标题区，支持右侧操作按钮插槽。

`SummaryCard`：首页统计卡片，例如钱包余额、我的任务、信用分等。

`WalletSummaryCard`：钱包页顶部概览卡，例如可用余额、可提现收益、信用分。

`EmptyState`：通用空状态展示。

这类组件特点是：样式和结构可复用，不绑定具体业务接口。

## 2. `components/dialog`：弹窗组件

位置：

```text
frontend/src/components/dialog
```

主要文件：

- `AnnouncementDialog.vue`
- `DisputeDialog.vue`
- `RatingDialog.vue`
- `RechargeDialog.vue`
- `WithdrawDialog.vue`
- `ResolveDisputeDialog.vue`

职责：

这里放全局业务弹窗。

各组件含义：

- `AnnouncementDialog`：管理员发布公告。
- `DisputeDialog`：学生或跑腿员发起投诉。
- `RatingDialog`：订单完成后评价。
- `RechargeDialog`：学生钱包充值。
- `WithdrawDialog`：跑腿员申请提现。
- `ResolveDisputeDialog`：管理员处理投诉。

这些弹窗一般只负责表单展示和事件抛出，真正提交逻辑在 `App.vue`。

## 3. `components/layout`：应用布局组件

位置：

```text
frontend/src/components/layout
```

主要文件：

- `AppSidebar.vue`
- `AppTopbar.vue`

职责：

`AppSidebar`：左侧导航栏，根据角色展示不同菜单。

`AppTopbar`：顶部栏，显示消息未读数、刷新和退出等操作。

当前导航规则来自 `utils/constants.ts` 中的 `navByRole`。

## 4. `components/order`：订单相关组件

位置：

```text
frontend/src/components/order
```

主要文件：

- `OrderCard.vue`
- `OrderDetailDrawer.vue`
- `OrderStatusTag.vue`
- `OrderTimeline.vue`

职责：

`OrderCard`：任务大厅和我的任务里展示单个订单卡片。它支持两种模式：

- `pool`：任务大厅模式，突出报酬、路线、接单按钮和接单资格。
- `mine`：我的任务模式，突出状态、下一步操作和详情入口。

当前 `OrderCard` 对任务类型做了中文映射：

- `EXPRESS`：快递代取。
- `FOOD`：食堂代买。
- `SHOPPING`：代买采购。
- `HELP`：帮个忙。
- 历史类型 `DOCUMENT`、`QUEUE`、`OTHER` 也显示为帮个忙。

`OrderDetailDrawer`：订单详情抽屉，展示基础信息、路线或服务地址、诉求/物品说明、状态轨迹、图片凭证、投诉记录和操作按钮。

`OrderStatusTag`：统一展示订单状态标签。

`OrderTimeline`：展示订单状态变化时间线。

## 七、`composables`：组合式逻辑

位置：

```text
frontend/src/composables
```

主要文件：

- `useCurrentUser.ts`
- `useDialogs.ts`
- `useOrderActions.ts`
- `useOrders.ts`

Composable 是 Vue Composition API 中用于复用逻辑的函数。

### `useCurrentUser.ts`

负责当前登录用户状态：

- 从 localStorage 读取用户和 token。
- 设置当前用户。
- 计算角色名称。
- 判断是否有信用分。
- 判断是否可以发布任务。

### `useDialogs.ts`

集中管理弹窗状态。

包括：

- 评价弹窗。
- 投诉弹窗。
- 处理投诉弹窗。
- 充值弹窗。
- 提现弹窗。
- 公告弹窗。
- 订单详情弹窗。
- 投诉详情弹窗。

这样 `App.vue` 不需要为每个弹窗重复写一堆 `ref` 和 `reactive`。

### `useOrderActions.ts`

封装通用确认动作。

例如确认完成订单、取消订单等操作，经常需要弹确认框、执行接口、刷新数据，这类重复逻辑可以放在这里。

### `useOrders.ts`

负责从全量订单中计算：

- 当前用户相关的我的任务。
- 任务大厅列表。
- 搜索、状态、任务类型、标签、加急、地点、区域、排序等筛选。

它的意义是：过滤和排序逻辑集中维护，页面组件只负责展示。

## 八、`utils`：工具和静态配置

位置：

```text
frontend/src/utils
```

主要文件：

- `constants.ts`
- `format.ts`
- `orderStatus.ts`

### `constants.ts`

放静态业务配置。

当前包含：

- `roleText`：角色中文名。
- `taskTypeOptions`：发布任务和任务大厅筛选使用的任务类型。
- `orderTagOptions`：任务标签。
- `statusOptions`：订单状态筛选。
- `navByRole`：不同角色侧边栏菜单。
- `orderPresets`：快递代取、食堂代买、代买采购三个快捷模板。

当前任务类型选项是：

```text
快递代取 EXPRESS
食堂代买 FOOD
代买采购 SHOPPING
帮个忙 HELP
```

### `format.ts`

放展示格式化函数。

主要函数：

- `formatMoney`：金额格式化。
- `formatDate`：时间格式化。
- `txText`：钱包流水类型中文化，例如充值、冻结、退款、结算、提现。
- `userSummary`：用户摘要展示。

### `orderStatus.ts`

放订单状态展示和业务提示。

主要职责：

- 把状态码转成中文。
- 决定状态标签颜色。
- 判断订单是否可以投诉。
- 根据当前用户和订单状态生成提示语。

## 九、`views`：页面级组件

位置：

```text
frontend/src/views
```

这里放完整页面。页面组件通常接收 `App.vue` 传入的数据和事件，不直接承担全局数据加载职责。

## 1. `LoginView.vue`

登录和注册页面。

当前登录页左侧是校园跑腿调度看板，展示校园任务路线和演示账号入口；右侧是登录/注册表单。

它只负责收集用户名、密码、注册信息，并通过事件交给 `App.vue` 调用接口。

## 2. `HomeView.vue`

角色化首页工作台。

学生看到：

- 发布快递代取。
- 发布食堂代买。
- 发布代买采购。
- 查看我的任务。
- 钱包充值。

跑腿员看到：

- 去任务大厅。
- 查看我的任务。
- 收益提现。
- 刷新任务。

管理员看到：

- 后台相关入口和提醒。

## 3. `PublishOrderView.vue`

学生发布任务页面。

当前发布流程分三步：

```text
选择模板 -> 填写任务信息 -> 确认费用和时间
```

当前业务规则：

- 快递代取、食堂代买、代买采购有快捷模板。
- 切换任务类型时，如果该类型有模板，可以套用该类型模板。
- 代买采购支持“骑手就近购买”和“指定店铺购买”。
- 代买采购不显示取件地址。
- 帮个忙只填写服务地址和详细诉求，不显示取件地址和送达地点。
- 地址输入框支持选择已保存地址，也支持直接输入新地址并询问是否保存。
- 发布前会请求系统建议报酬。
- 发布时可以上传图片凭证。

## 4. `TaskPoolView.vue`

跑腿员任务大厅。

负责展示可接任务，并提供筛选：

- 关键词。
- 任务类型。
- 标签。
- 是否加急。
- 取件/送达地点。
- 区域。
- 地点类型。
- 排序方式。

真正的订单卡片由 `OrderCard.vue` 渲染。

## 5. `MyOrdersView.vue`

我的任务页面。

学生用于查看自己发布的任务；跑腿员用于查看自己接取的任务。

支持：

- 关键词搜索。
- 状态快捷筛选。
- 按订单状态展示可执行操作。

## 6. `WalletView.vue`

钱包/收益页面。

学生看到：

- 可用余额。
- 冻结金额。
- 钱包充值。
- 充值、冻结、退款、支付流水。

跑腿员看到：

- 可提现收益。
- 申请提现。
- 结算和提现流水。
- 不显示冻结金额。

## 7. `CommonAddressView.vue`

学生常用地址管理页面。

用于创建、修改、删除、设为默认地址。

发布任务时，取件地址、送达地点、服务地址都可以从这些常用地址中选择。

## 8. `NotificationCenterView.vue`

消息中心页面。

展示订单、钱包、投诉、系统等通知，支持：

- 分页。
- 标记已读。
- 全部已读。
- 跳转相关订单或业务。

## 9. `ProfileView.vue`

个人信息页面。

用于修改昵称、手机号、学号等基础资料。

## 10. `AdminDashboardView.vue`

管理员后台页面。

功能包括：

- 平台总览指标。
- 订单趋势图。
- 任务类型统计。
- 订单状态统计。
- 投诉状态统计。
- 跑腿员排行。
- 钱包流水统计。
- 用户管理。
- 投诉处理。
- 校园地点维护。
- 操作日志查询。

它依赖 ECharts 绘制图表。

## 十、`stores`：状态管理预留目录

位置：

```text
frontend/src/stores
```

当前目录为空。

项目已经注册了 Pinia，但当前主要状态仍集中在 `App.vue` 和 composables 中。以后如果全局状态继续变多，可以把用户、订单、通知等状态逐步迁移到 Pinia store。

## 十一、当前几个重要页面流转

### 1. 登录流转

```text
LoginView 提交用户名密码
  -> App.vue doLogin()
  -> api/login()
  -> 保存 token 和 currentUser
  -> loadData()
  -> 根据角色进入默认页面
```

### 2. 学生发布快递/食堂/采购任务

```text
HomeView 快捷入口
  -> App.vue applyPreset()
  -> 进入 PublishOrderView 第二步
  -> 学生补充信息
  -> fetchRewardSuggestion()
  -> submitOrder()
  -> createOrder()
  -> uploadProofs()
  -> 进入 MyOrdersView
```

### 3. 学生发布帮个忙

```text
PublishOrderView 选择任务类型 HELP
  -> 只显示服务地址和详细诉求
  -> 服务地址同步到 pickupAddress 和 deliveryAddress
  -> createOrder()
  -> OrderCard / OrderDetailDrawer 按服务地址展示
```

### 4. 跑腿员接单

```text
TaskPoolView 展示任务大厅
  -> useOrders 根据筛选条件计算列表
  -> OrderCard 展示任务和接单按钮
  -> App.vue acceptTask()
  -> api/acceptOrder()
  -> loadData()
```

### 5. 跑腿员收益提现

```text
WalletView 点击申请提现
  -> WithdrawDialog 输入金额
  -> App.vue submitWithdraw()
  -> api/withdrawWallet()
  -> 后端生成 WITHDRAW 流水
  -> loadData()
```

### 6. 查看订单图片

```text
OrderDetailDrawer 打开
  -> App.vue 加载附件列表
  -> OrderDetailDrawer 调 fetchOrderAttachmentContent()
  -> 后端鉴权读取图片
  -> 前端用 blob URL 预览
```

## 十二、答辩时可以这样概括

```text
前端采用 Vue 3 + TypeScript + Vite 架构。

main.ts 是入口；
App.vue 负责全局状态、页面切换和业务动作连接；
views 是页面级组件；
components 是可复用组件；
composables 复用用户、弹窗、订单筛选等逻辑；
api 统一封装 axios 请求和后端数据类型；
utils 放静态配置、格式化和订单状态规则；
style.css 管理全局页面样式。

前端根据用户角色展示不同菜单和工作台：学生发布任务，跑腿员接单和提现，管理员处理后台统计和投诉。
```

## 十三、最重要的理解

前端最核心的分层是：

```text
App.vue
  -> views
  -> components
  -> composables
  -> api
  -> utils
```

其中：

- `App.vue` 负责全局数据和业务动作。
- `views` 负责完整页面。
- `components` 负责可复用 UI。
- `composables` 负责可复用逻辑。
- `api` 负责和后端通信。
- `utils` 负责静态配置和展示工具。

理解这条链路，就能快速知道一个功能应该改哪里。
