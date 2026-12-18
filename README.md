# 优选商城 · Java 电商交易与 AI 客服

一个可在本机运行的电商项目。买家可以选规格、下单、模拟支付和申请整单退款；客服可以查本人订单、从在售商品中选规格、引用商家发布的知识库回答政策问题。运营后台负责商品、订单、会员权益、模型、知识库与智能体版本管理。

**当前边界**：支付与退款均为模拟流程，物流只展示商家登记的信息。客服已有 RAG 和只读商品工具；没有自主下单、自动批准退款或通用多 Agent 执行引擎。当前部署面向本机，不提供公共演示账号。

[启动与升级](docs/setup.md) · [商城验收](docs/features.md) · [AI 与知识库](docs/ai.md) · [架构图](docs/architecture.md) · [测试](docs/development.md) · [路线图](docs/roadmap.md) · [技术问答](docs/interview.md)

## 五个体验场景

| 场景 | 操作 | 重点观察 |
| --- | --- | --- |
| 交易与查单，无需模型 | 注册买家，选规格并下单，再问客服「我现在有什么订单？」 | 本地查单只展示当前用户的订单。模拟支付后重新打开会话，卡片状态随订单更新。 |
| 按预算推荐，需要支持工具调用的聊天模型 | 问「轻薄笔记本电脑有什么颜色？」再问「6000 元以内呢？」 | 示例数据中只剩银灰色；商品卡使用数据库实际命中的规格。选择后手动加购。 |
| 多轮售后，需要发布知识库 | 用[示例 FAQ](商城客服知识库.md)配置检索，依次问「买了东西不喜欢怎么办？」「那要寄回去吗？」「运费谁出？」 | 展开参考资料，核对是否引用退货运费而非下单运费。再问资料中没有的「支持价保 30 天吗？」观察拒绝猜测的行为。 |
| [智能体配置与调试](docs/agents.md)，需要超级管理员 | 在 AI 管理中心用导购模板保存草稿、发布 V1、启用，试搜「耳机」。再取消授权并发布 V2。 | 草稿与发布版本互不覆盖；调试只使用本地商品数据，V2 不再提供试搜。回滚到 V1 会新增 V3，买家端不切换。 |
| [只读工具中心](docs/tools.md)，无需模型 | AI 管理中心 → 智能体管理 → 工具中心 → 结算试算 → 填入演示组合 → 运行。 | 按真实 SKU、运费和当前账号权益计算预算差额；不会修改购物车、库存或权益。 |

模型问答和向量化按所配置服务计费。只想看系统如何工作，可以直接跑隔离测试，使用内置模拟模型，无需 API Key。

## 快速启动

**Windows 本机**：需 Python 3.8+、JDK 17、Maven、Node.js 22 或 24、MySQL 8（含 `mysqld`、`mysql`、`mysqladmin`）及 `redis-server`，命令均从仓库根目录执行。

```powershell
mvn -f mall/pom.xml package
npm --prefix mall-shop ci
npm --prefix mall-admin ci
.\启动商城.cmd
```

等待打印地址后打开 [买家端](http://localhost:5173/) 或 [运营后台](http://localhost:5174/admin/)，结束时运行 `停止商城.cmd`。第一次启动生成独立演示库与管理员初始密码，详见[启动手册](docs/setup.md)。不要分享 `.mall-demo/`。

**Docker Compose**：按[启动手册](docs/setup.md)复制 `.env.example`、填写六项必填配置，从源码构建。默认仅监听本机 `127.0.0.1:8088`。已有数据库先备份并按顺序执行增量迁移，**禁止重新导入 `schema.sql`**。

## 验证当前源码

```powershell
# 快速：分层、配置、迁移顺序、前端单元测试
python -X utf8 tests/verify.py
# 完整：额外打包 Java、构建双端并运行隔离 MySQL / Redis / 模拟模型测试
python -X utf8 -u tests/verify.py --full
```

完整测试需要先安装两端前端依赖和上述 Windows 工具。Maven 依赖已缓存可加 `--offline`。临时构建不覆盖正在运行的服务，详见[测试手册](docs/development.md)。

## 从哪里读代码

| 目录 | 内容 |
| --- | --- |
| [mall](mall/) | Java 17、Spring Boot 3.5.6、Spring AI 1.1.8、MyBatis-Plus、MySQL、Redis；按业务模块组织的单体 API |
| [mall-shop](mall-shop/) | Vue 3、Pinia、Element Plus；交易流程、客服抽屉与 SSE 解析 |
| [mall-admin](mall-admin/) | 运营后台，单独的登录态与 `/admin/` 部署路径 |
| [deploy](deploy/) | Windows 演示、增量迁移清单、前端镜像和 Nginx 反代 |
| [tests](tests/) | 分层检查、配置校验、独立回归环境及模型替身 |
| [docs](docs/) | 操作手册、架构取舍、评审记录和下一阶段验收标准 |
