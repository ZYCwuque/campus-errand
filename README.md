# 校园跑腿代取系统

一个面向校园场景的跑腿代取平台，覆盖「发布任务 → 接单履约 → 资金结算 → 信用约束 → 平台治理」完整闭环。

## 技术栈

- 前端：Vue 3 + TypeScript + Element Plus + Vite
- 后端：Spring Boot 3 + MyBatis Plus + Spring Security + JWT
- 数据库：MySQL 8
- 小程序：uni-app（Vue 3 + TypeScript）微信小程序

## 核心功能

- 学生发布任务（支持模板、标签、加急、常用地址、校园地点、建议报酬）
- 跑腿员任务大厅接单与履约（接单资格限制）
- 订单状态流转：`PENDING -> ACCEPTED -> PICKED_UP -> DELIVERED -> COMPLETED`
- 钱包冻结、退款、结算
- 评价、投诉、管理员处理投诉
- 信用分变动与恢复
- 站内消息通知
- 订单超时处理
- 图片凭证上传（发布/取件/送达/投诉）
- 管理员统计图表、操作日志审计、校园地点维护
- 高德地图选址/路线规划（可选；未配置 Key 时订单详情页自动降级为模拟校园地图，地址可手动填写，小程序路线估算自动使用本地距离兜底）

## 目录结构

```text
campus-errand/
├── backend/          # Spring Boot 后端
├── frontend/         # Vue 3 管理端 / 用户端
├── miniprogram/      # uni-app 微信小程序
├── database/         # SQL 初始化与增量升级脚本
├── docs/             # 设计文档、API 文档、部署指南
└── scripts/          # 快捷启动 / 初始化 / 打包脚本
```

## 环境要求

- JDK 17
- Maven 3.8+
- Node.js 18+
- MySQL 8+

## 快速开始

### 1. 初始化数据库

```bash
mysql -u root -p < database/init.sql
```

脚本会创建 `campus_errand` 数据库并写入演示账号与示例数据。

### 2. 配置后端

后端默认连接 `localhost:3306`、数据库 `campus_errand`、用户 `root`、密码 `123456`。
如本机环境不同，通过环境变量覆盖（无需修改代码）：

| 环境变量 | 说明 | 默认值 |
| --- | --- | --- |
| `DB_HOST` | MySQL 主机 | `localhost` |
| `DB_PORT` | MySQL 端口 | `3306` |
| `DB_NAME` | 数据库名 | `campus_errand` |
| `DB_USERNAME` | 数据库用户 | `root` |
| `DB_PASSWORD` | 数据库密码 | `123456` |
| `JWT_SECRET` | JWT 签名密钥（至少 32 字节，生产环境请务必修改） | 本地开发默认值 |
| `ATTACHMENT_UPLOAD_DIR` | 上传附件保存目录 | `./uploads/order-attachments` |
| `AMAP_WEB_SERVICE_KEY` | 高德 Web 服务 Key（可选） | 空 |

Windows 也可以直接运行交互式初始化脚本（会询问 MySQL 密码并生成不提交的本地环境文件）：

```bat
scripts\init-db.bat
```

### 3. 启动后端

```bash
cd backend
mvn spring-boot:run
```

- 后端 API：`http://localhost:8080/api`
- Swagger：`http://localhost:8080/swagger-ui.html`

### 4. 启动前端

```bash
cd frontend
cp .env.example .env
npm install
npm run dev
```

前端地址：`http://localhost:5173`

`.env` 说明：

- `VITE_API_BASE_URL`：后端接口地址，默认 `http://localhost:8080/api`
- `VITE_AMAP_KEY` / `VITE_AMAP_SECURITY_CODE` / `VITE_AMAP_WEB_SERVICE_KEY`：高德地图 Key，可选；留空时仍可手动填写地址并正常下单，订单详情页自动降级为模拟校园地图（若需启用高德选址与后端骑行路线规划，请同时在后端配置 `AMAP_WEB_SERVICE_KEY`）

### 5. 启动微信小程序（可选）

```bash
cd miniprogram
cp .env.example .env
npm install
npm run build:mp-weixin
```

用微信开发者工具导入 `miniprogram/`（或 `miniprogram/dist/build/mp-weixin/`）。

- `.env` 中 `VITE_API_BASE_URL` 需填写手机可访问的 HTTPS 地址（真机调试/体验版），本地开发者工具可使用 `http://localhost:8080/api`
- 高德小程序 Key 通过 `VITE_AMAP_WEIXIN_KEY` 配置，可选
- 微信小程序 AppID 默认使用测试号 `touristappid`，请替换为你自己的 AppID（`miniprogram/manifest.json` 与 `miniprogram/src/manifest.json`）

## 演示账号

| 角色 | 用户名 | 密码 |
| --- | --- | --- |
| 学生 | `student` | `123456` |
| 跑腿员 | `runner` | `123456` |
| 跑腿员（小程序演示） | `runner2` | `123456` |
| 管理员 | `admin` | `123456` |

> 以上仅为本地演示数据，部署到公网前请修改密码并更换 `JWT_SECRET`。

## 历史库增量升级

已有旧版数据库时，按需执行 `database/upgrade-*.sql` 增量脚本。全新初始化只需执行 `database/init.sql`。

## 文档

- 接口文档：[docs/api.md](docs/api.md)
- 系统设计：[docs/design.md](docs/design.md)
- 功能模块与交互逻辑：[docs/功能模块设计与交互逻辑.md](docs/功能模块设计与交互逻辑.md)
- 后端文件联动详解：[docs/后端文件联动详解.md](docs/后端文件联动详解.md)
- 核心功能集成说明：[docs/core-feature-integration.md](docs/core-feature-integration.md)
- 后端核心目录说明：[docs/backend-core-folders.md](docs/backend-core-folders.md)
- 前端核心目录说明：[docs/frontend-core-folders.md](docs/frontend-core-folders.md)
- 测试清单：[docs/test-checklist.md](docs/test-checklist.md)

## 构建验证

```bash
# 后端编译与单元测试
cd backend && mvn test

# 前端类型检查与构建
cd frontend && npm run build

# 小程序测试与微信端构建
cd miniprogram && node --test orderParity.text.test.mjs && npm run build:mp-weixin
```

## 安全说明

- 仓库不包含任何真实数据库密码、高德 Key、JWT 密钥或个人环境配置
- 请从各目录的 `.env.example` 复制生成本地 `.env`，不要提交 `.env` 文件
- 演示账号、初始数据均为虚构数据，不涉及真实个人信息

## License

[MIT](LICENSE)
