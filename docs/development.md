# 开发与验证

[项目首页](../README.md) · [启动与升级](setup.md) · [商城验收](features.md) · [AI 与知识库](ai.md) · [开发与测试](development.md)

## 一条命令验收

从项目根目录运行，要求 Python 3.8+、Node.js 22 或 24。快速检查只需要标准库和项目源码，不要求先启动商城。

```powershell
python -X utf8 tests/verify.py
```

按顺序检查 Java 分层、迁移清单和 Compose 初始化顺序、配置模板、文档相对链接、两端源码中的 `*.test.js`。任一步失败即返回非零退出码。配置检查只核对声明，不读取 `.env`，不代替 Docker 的语法校验或实际启动。

```powershell
# 首次准备前端依赖，已有 node_modules 时可跳过
npm --prefix mall-shop ci
npm --prefix mall-admin ci
# 完整构建与回归（Windows，额外要求 JDK 17、Maven 和下文的数据库工具）
python -X utf8 -u tests/verify.py --full
# Maven 依赖已缓存时可加 --offline，不会自动安装 npm 依赖
```

完整模式用临时目录中的 `pom.xml` 和 `mall/src` 打包，前端构建也输出到临时目录。验证的是当前源码，**不会替换正在运行的演示 JAR 或两端 dist**。要更新演示，先停止演示服务，再正式打包、启动。不要开两个完整测试实例，不要用 `python -O` 或 `PYTHONOPTIMIZE` 禁用断言。

| 服务 | 隔离测试 | 本机演示 |
| --- | ---: | ---: |
| MySQL | 33481 | 33482 |
| Redis | 15393 | 15394 |
| Java API | 18392、18393（商品缓存与 AI 并发双实例验证） | 8080 |
| 模拟模型 | 18493 | 不启动模拟模型 |

## 提交约定

1. 从一个能复现的问题开始，先定可观察的验收结果。不要把尚未实现的功能写进 README 的现状部分。
2. 新增数据库变更放在 `mall/src/main/resources/db/phase*.sql`，只追加幂等增量脚本。在 `deploy/migrations.py` 登记，给 Compose 追加对应数字顺序挂载，并同步 [手工升级清单](setup.md)。`schema.sql` 只用于新库。测试会连跑两轮迁移并检查旧配置及文件。
3. Java 接口改动在 `tests/smoke.py` 增加成功、拒绝、异常路径；新增模型行为同时维护 `tests/run.py` 的模拟响应。浏览器流式协议、纯函数在对应 `src/` 中放 `*.test.js`。模拟测试不代表真实模型正确率。
4. 运行快速检查，涉及数据库、交易、AI 或构建时跑完整回归。查看 `git diff --check`、`git diff --cached --stat`，只暂存本次变更。
5. 不提交账号、密钥、简历、日志、真实数据库、上传文件或本机调试产物。`.mall-demo/`、`.mall-showcase/` 和 `.checks/` 不是项目依赖，不要从中复制配置或运行历史生成脚本。

## 后端分层约定

业务按 `mall/src/main/java/com/yourname/mall/module/<模块名>/` 组织。调用方向为 `controller → service → mapper`：

- `controller/` 处理 HTTP 参数校验、响应包装、下载与 SSE 传输；不注入 Mapper、不定义事务。`task/` 和启动入口也通过服务处理业务。
- `service/` 做业务校验、权限范围、状态流转和事务管理。简单服务可直接使用 `@Service` 类，有接口的服务将实现放进 `service/impl/`。不要把外部模型请求或耗时的文档解析包在数据库事务里。
- `mapper/` 在 MyBatis-Plus 下访问数据库，实体 CRUD 复用 `BaseMapper`；多表查询、行锁和条件更新使用具名参数的 Mapper 方法。列表与导出复用查询，`common/result/PageResult` 负责分页响应和导出条数限制。
- `dto/`、`vo/`、`entity/` 分别表示输入、输出和持久化对象。例如知识库从 `knowledge/controller/KnowledgeController` 进入，分别委托 `KnowledgeService` 和 `KnowledgeDocumentService`；后台解析走 `KnowledgeParseTask → KnowledgeParseService`；检索走 `KnowledgeIndexController → KnowledgeIndexService → KnowledgeIndexMapper`，异步建索引走 `KnowledgeIndexTask → KnowledgeIndexWorker`。

可单独运行 `python tests/check_layers.py` 检查层间依赖。下方的集成测试也会先执行这项检查。若从旧目录结构升级，建议使用 `mvn -f mall/pom.xml clean package` 清理旧的编译产物，无需额外修改数据库。

## 分步执行（会生成正式构建产物）

```powershell
mvn -f mall/pom.xml package
npm --prefix mall-shop run build
npm --prefix mall-admin run build
node --test mall-shop/src/api/chat.test.js mall-shop/src/components/chat/format.test.js
python tests/run.py
```

`tests/run.py` 在 Windows 下使用 Python 3 标准库，知识库回归测试使用项目根目录的 `商城客服知识库.md` 作为样例。请先打包后端，确保 `java`、`mysqld`、`mysql`、`mysqladmin`、`redis-server` 均在 PATH。测试只监听本机 `33481`、`15393`、`18392`、`18393`、`18493`，若端口已占用会中止。每次在临时目录初始化独立 MySQL，核验数据目录后再导入种子表；Redis、应用和模拟模型独立运行，最后会短暂启动第二个 Java 实例验证[商品缓存](product-cache.md)和[跨实例并发保护](protection.md)，并重启测试专用 Redis 验证降级恢复。最后在同一临时 MySQL 新建独立库，验证 D1 双访客隔离、只读后台、无模型试算和过期清理；测试完成即退出。不使用现有商城库、真实 API Key 或外部 AI 服务。不要单独运行 `tests/smoke.py`。

## 可选 RabbitMQ 回归

默认完整回归不需要队列。`--full --rabbit` 使用单独的本机 RabbitMQ、临时数据库和专属队列，额外验证发布故障后重启恢复、同一事件重复消费，见[测试前置条件](delivery.md)。两种完整回归不能并行运行。
