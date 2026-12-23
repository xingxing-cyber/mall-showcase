# 启动、配置与数据库升级

[项目首页](../README.md) · [启动与升级](setup.md) · [商城验收](features.md) · [AI 与知识库](ai.md) · [开发与测试](development.md)

命令均从仓库根目录执行。以下三种方式**选一种**，不要让两套服务共用同一端口或数据库。

| 方式 | 配置来源 | 商城 / 后台 | 数据位置 |
| --- | --- | --- | --- |
| Windows 访客体验 | [独立作品站](showcase.md)，`deploy/demo.py --showcase` | 5183 / 5183/admin/（内部转发 5184） | `.mall-showcase/`，过期访客定期回收 |
| Windows 本地演示 | `deploy/demo.py` 创建独立配置，以 `prod` 启动 Java | 5173 / 5174 | `.mall-demo/`，停止后保留 |
| Compose | 根目录 `.env` 注入容器，Java 使用 `prod` | 8088 / 8088，后台路径 `/admin/` | 命名卷，升级前备份 |
| 手动开发 | 启动进程的环境变量，默认 `dev` | 5173 / 5174 | 自备 MySQL / Redis |

第一次运行 Windows 演示需先从源码准备依赖（JDK 17、Maven、Node.js 22 或 24）：

```powershell
mvn -f mall/pom.xml package
npm --prefix mall-shop ci
npm --prefix mall-admin ci
```

## Windows 快速演示（本机）

双击根目录 **启动商城.cmd**，等窗口显示地址后访问商城 `http://localhost:5173/` 或运营后台 `http://localhost:5174/admin/`。运行时保留启动窗口，结束请双击 **停止商城.cmd**。若已运行，不需要重复启动。

- 前提：已打包 `mall` 且两个前端均已安装依赖，Python 3.8+、Java 17、Node、MySQL 8（含 mysqld/mysql/mysqladmin）及 redis-server 在 PATH 中。
- 只监听本机。独立 MySQL 端口 33482，Redis 端口 15394，API 端口 8080；不使用原 MySQL 服务或正式 `.env`。首次创建独立演示库，后续保留该库数据。演示模式默认不连接外部 AI，启用方式见 [AI 配置](ai.md#ai-配置可选)。
- 买家可自行注册。管理账号为 `admin`，首次生成的密码在 `.mall-demo/admin.txt`。`.mall-demo` 含本地数据、密钥和日志，请勿分享或提交。要切回正常开发模式，先停止演示服务，再按下文启动。

## 方式一：Docker Compose

安装 Docker Compose 后，在项目根目录执行：

```powershell
if (!(Test-Path .env)) { Copy-Item .env.example .env }
# 在编辑器内填写 .env 的六个必填项
# MYSQL_ROOT_PASSWORD、MYSQL_PASSWORD、REDIS_PASSWORD、JWT_SECRET、MALL_PAY_SECRET、MALL_ADMIN_PASSWORD
docker compose config --quiet
docker compose up -d --build
docker compose ps
```

- 商城：<http://localhost:8088/>；管理端：<http://localhost:8088/admin/>。可通过 `HTTP_PORT` 修改宿主机端口。
- `admin` 为保留账号。首次启动用 `MALL_ADMIN_PASSWORD` 初始化（至少 12 个字符、最多 72 字节），只会创建缺失账号或替换原方案里不可用的示例散列。已有自设密码不会被重置。`JWT_SECRET` 至少 32 字节。请使用各不相同的强随机值，勿提交 `.env`。
- 仅 Nginx 绑定本机回环地址。数据库、Redis 和 API 通过内部网络访问。新 MySQL 数据卷首次启动才会导入建表脚本。`docker compose down` 保留数据卷；不要加 `-v`。更新 `.env` 不会自动修改已有 MySQL 数据卷中的密码。
- 仅作本地演示。对公网开放前，需另配域名、HTTPS、安全策略和备份，并替换模拟支付。Nginx 为 SSE 关闭代理缓冲，前后端同源。

## 方式二：本机开发（无需 Docker）

需要 Java 17、Maven、Node.js 22 或 24、MySQL 8、Redis。启动 MySQL 和 Redis 后，在三个终端分别运行下列命令。Compose 的 `.env` 不会被本地 Java 自动读取。

**数据库升级：已有库只执行增量脚本，切勿重跑 `schema.sql`（含 `DROP TABLE`）。** Windows 一键演示会在启动时自动执行增量脚本，全新 Compose 数据卷也会依次执行基础建表和十八个增量脚本。已有 Compose 数据卷先备份并执行 `docker compose up -d mysql`，再用 `docker compose exec mysql mysql -uroot -p mall` 进入 MySQL，依次执行 `source /docker-entrypoint-initdb.d/02-phase1.sql`、`source /docker-entrypoint-initdb.d/03-phase2a.sql`、`source /docker-entrypoint-initdb.d/04-phase2b.sql`、`source /docker-entrypoint-initdb.d/05-phase3a.sql`、`source /docker-entrypoint-initdb.d/06-phase3b.sql`、`source /docker-entrypoint-initdb.d/07-phase4a.sql`、`source /docker-entrypoint-initdb.d/08-phase4b1.sql`、`source /docker-entrypoint-initdb.d/09-phase4b2.sql`、`source /docker-entrypoint-initdb.d/10-phase4b3.sql`、`source /docker-entrypoint-initdb.d/11-phase4b5.sql`、`source /docker-entrypoint-initdb.d/12-phase4c1.sql`、`source /docker-entrypoint-initdb.d/13-phase4c3.sql`、`source /docker-entrypoint-initdb.d/14-phase4c4.sql`、`source /docker-entrypoint-initdb.d/15-phase4c5.sql`、`source /docker-entrypoint-initdb.d/16-phase5e1.sql`、`source /docker-entrypoint-initdb.d/17-phase5e2.sql`、 `source /docker-entrypoint-initdb.d/18-phase5e3.sql` 和 `source /docker-entrypoint-initdb.d/19-phase5d1.sql`，之后更新 API 和前端。已有容器如缺少新挂载，先用当前版本的 Compose 文件重新创建 MySQL 容器并保留数据卷。

手动开发时，在项目根目录用 `mysql -u root -p --default-character-set=utf8mb4` 登录 MySQL。仅全新空库先执行 `source mall/src/main/resources/db/schema.sql`。随后新旧库都要执行：

```sql
USE mall;
source mall/src/main/resources/db/phase1.sql
source mall/src/main/resources/db/phase2a.sql
source mall/src/main/resources/db/phase2b.sql
source mall/src/main/resources/db/phase3a.sql
source mall/src/main/resources/db/phase3b.sql
source mall/src/main/resources/db/phase4a.sql
source mall/src/main/resources/db/phase4b1.sql
source mall/src/main/resources/db/phase4b2.sql
source mall/src/main/resources/db/phase4b3.sql
source mall/src/main/resources/db/phase4b5.sql
source mall/src/main/resources/db/phase4c1.sql
source mall/src/main/resources/db/phase4c3.sql
source mall/src/main/resources/db/phase4c4.sql
source mall/src/main/resources/db/phase4c5.sql
source mall/src/main/resources/db/phase5e1.sql
source mall/src/main/resources/db/phase5e2.sql
source mall/src/main/resources/db/phase5e3.sql
source mall/src/main/resources/db/phase5d1.sql
```

从 E4 升级到 D1 追加 `phase5d1.sql`，默认不开启[访客模式](showcase.md)。从 E3 升级到 E4 不需要新增 SQL，按需调整[服务保护和 AI 额度](protection.md)后重新构建并重启。可选的 [RabbitMQ 部署与验收](delivery.md) 不影响原启动方式。十八个增量脚本可重复执行。从 E2 升级到 E3 追加 `phase5e3.sql`，为存量商品初始化资料版本。从 E1 升级到 E2 追加 `phase5e2.sql`，默认没有秒杀活动。从 C6 升级到 E1 追加 `phase5e1.sql`，已有站内信不重新发送。从 C4 升级到 C5 追加 `phase4c5.sql`，旧任务仍显示原摘要。从 C3 升级到 C4 追加 `phase4c4.sql`，历史对话不补建加购任务。从 C1 / C2 升级到 C3 只需追加 `phase4c3.sql`（默认不向买家开放任何智能体）。从 B5 升级到 C1 只需执行 `phase4c1.sql`（智能体草稿和版本表）。更早版本需先补齐之前的迁移。第四阶段 B3 / B4 的库需先补 `phase4b5.sql`，新增卡片关联和反馈表。第四阶段 B2 / B2.5 的库在此之前还需补 `phase4b3.sql`，新增客服引用设置、检索日志与消息来源关联，默认关闭，不会重建索引。第四阶段 B1 的库应先补 `phase4b2.sql`，新增索引任务和向量表，不自动向量化历史文档。第四阶段 A 的库需先补 `phase4b1.sql`，新增知识库、文档和片段表。第三阶段 B 的库应先执行 `phase4a.sql`，原位扩展 `ai_settings`，新增模型选择、提示词版本和调用统计表，保留原模型和加密密钥。升级前先备份，迁移账号还需具备脚本要求的读写、ALTER、CREATE 和 REFERENCES 权限。MySQL 和应用时区请统一设为 Asia/Shanghai。

```powershell
# 终端 1：先配置本地环境（示例为占位符，请替换）
$env:MYSQL_PASSWORD = '你的数据库密码'
$env:MALL_ADMIN_PASSWORD = '请替换为独立的管理员初始密码'
$env:JWT_SECRET = '请替换为至少32字节的独立随机密钥'
# 非默认连接另设 MYSQL_HOST、MYSQL_PORT、MYSQL_USER、MYSQL_DB、REDIS_HOST、REDIS_PORT、REDIS_PASSWORD
mvn -f mall/pom.xml package
java -jar mall/target/mall-0.0.1-SNAPSHOT.jar
```

```powershell
# 终端 2：商城 http://localhost:5173/
cd mall-shop
npm ci
npm run dev
```

```powershell
# 终端 3：管理端 http://localhost:5174/admin/
cd mall-admin
npm ci
npm run dev
```

两个 Vite 服务默认代理 `/api` 到 `127.0.0.1:8080`。默认未支付订单超时为开发环境 2 分钟、生产环境 30 分钟，后台设置可覆盖默认值；后台初次登录需要按上面方式设置管理员密码。商品图片支持 URL，示例商品使用本地 SVG。商品详情和评价按纯文本展示。
