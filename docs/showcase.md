# D1 · 作品演示模式

[返回首页](../README.md) · [部署与迁移](setup.md)

默认关闭，不替代日常商城。使用独立数据库、Redis、端口和密钥，不能把已有商城直接改成访客站。

## Windows 本地体验

先按首页准备依赖并打包最新 JAR，双击 `启动访客演示.cmd` / `停止访客演示.cmd`，或在仓库根目录运行：

```powershell
python -X utf8 deploy/demo.py --showcase
# 另开窗口停止，普通商城不受影响
python -X utf8 deploy/demo.py --showcase --stop
```

打开 [演示商城](http://localhost:5183/) 或 [只读运营后台](http://localhost:5183/admin/)。两端同源，5184 仅为开发环境内部转发端口。首次启动在 `.mall-showcase/` 初始化独立库；API 8081、MySQL 33483、Redis 15395，仅监听本机。演示站只读取独立的 `.mall-showcase/ai.json`；普通商城仍用 5173 / 5174，双方密钥不互通。

## 体验路径

1. 在原版商城直接逛商品，点「一键体验」或顶部「体验管理后台」创建独立的 1 小时 DEMO 身份，无需密码。商城、后台共用此身份。不要填写真实个人信息。
2. 查看自己的示例订单、物流和优惠券，调整示例购物车、试算价格并提交演示订单。订单仅写入隔离的演示库；页面会提示当前为演示模式，不支持支付调用，不会真实扣款或发货。支付、售后、资料修改或上传仍不开放。客服「我现在有什么订单？」由本地服务查询，不把示例订单发给模型、不消耗 AI 额度。其他客服提问调用真实模型：每个临时账号每天最多 20 轮（北京时间零点重置），所有访客合计最多 60 次模型请求/日。轮数不是费用估算，模型供应商仍可能收费；请勿输入个人信息或敏感内容。
3. 切换到原版后台查看经营概览、商品库存、订单物流、营销、会员和服务监控。经营报表只统计公共模拟交易；用户、订单、物流、售后及会员明细仅展示公共样例和当前访客。后台按方法和路径逐项授权，禁止写入、导出、管理角色、查看配置或访问操作日志。
4. 在「系统管理 → AI 管理中心」调试六个只读工具，查看参数、结果和耗时。商城客服的「导购试算」保留固定编排：默认笔记本和耳机用券后 6398 元，预算 6300 时超出 98 元。以上均非模型推理。模型自主选工具、发布和追踪请使用普通站的[多步导购](guide.md)。
5. 退出只清除本地身份。令牌和数据库有效期双重校验，过期后不能再访问；留出 5 分钟处理在途请求，每 30 秒分批清理最多 50 位过期访客及关联记录。停机期间延至下次启动演示站。只清理 `demo_guest` 标记的正 ID 过期访客，不按账号前缀删除。清理前取消仍待支付的订单，释放占用，再删除关联明细。

### 本地模型配置

首次运行会建立独立的 `.mall-showcase/ai.json` 模板；填好 OpenAI 兼容模型地址、名称和 API Key 后重启演示站。不会继承普通商城配置。该文件已被 Git 忽略，切勿提交或截图分享。模型请求可能收费。

## 单独部署

按[部署说明](setup.md)为全新的 Compose 项目准备独立的环境文件和随机密钥，复制 `.env.example` 为独立的 `.env.showcase`，生成并填写独立密钥，再设置 `MALL_DEMO_ENABLED=true`、`MALL_DEMO_SEED_PRODUCTS=true`、`AI_BASE_URL`、`AI_MODEL` 和 `AI_API_KEY`。服务器 Compose 部署从环境文件读取模型配置；本地 Windows 启动器才使用 `.mall-showcase/ai.json`。请使用独立密钥，并在模型供应商侧设置低消费预算和用量告警。服务端强制每账号每日 20 轮、全站最多 60 次外呼；Redis 不可用时拒绝外呼。使用独立项目名、卷、域名和端口，例如 `docker compose -p mall-showcase --env-file .env.showcase up -d --build`。不要复用生产库；启动时检测到非管理员的普通账号会拒绝开启。保持数据库、Redis 和 API 在内网，仅通过网关访问 `/` 与 `/admin/`。上线前另行配置 HTTPS、可信代理、入口限流、资源监控和备份清理策略，不对公网开放 Vite 或本机启动脚本。

### 演示业务数据

仅在独立访客演示库同时设置 `MALL_DEMO_ENABLED=true` 和 `MALL_DEMO_SEED_PRODUCTS=true`。API 启动时先补齐目录，再由 `ShowcaseHistory` 统一生成交易及关联数据。不要单独执行 `showcase-*.sql`：它们依赖同一事务内的订单、SKU、样例用户和初始化顺序。普通站不要启用；单独开启种子开关会拒绝启动。

- 标准目录有 24 款商品（手机、笔记本、耳机音响各 8 款），每款 2 个规格。参数为虚构商品的示例数据，48 张 SVG 插画随商城前端部署，不依赖外部图床。
- 保留两级分类。演示站直接展示在售分类，按规格里的「类型」「主打功能」组合筛选，例如「耳机音响 → 头戴式 → 空间音频」。筛选在分页前完成；点击规格切换对应配图、参数、价格和库存。
- 预留 SPU 1–24、SKU 1–48。脚本会补齐缺失记录，按原始分类、名称、副标题和占位图识别旧版样例，升级资料并轮换详情缓存版本。保留已有价格、库存、非零累计销量、上下架状态和订单快照；首次生成历史时，零销量商品按有效成交件数初始化。不删除或重建数据卷。若演示 ID 已被自定义商品占用，请先检查冲突，不要清库。

#### 查看与核对

- **交易**：后台 → 订单管理，搜索 `8800000000000000230`。这笔头戴式耳机订单使用了会员折扣、50 元焕新券及 300 积分抵扣，收货后申请退款。查看支付流水、物流、审核结果和权益撤销，再从会员页搜索 `sample_035` 对照积分流水。金额取自当前库首次生成样例时的价格，非真实销售额。
- **统计**：240 笔订单中有 181 笔已完成、15 笔待收货、5 笔待发货、5 笔售后中、15 笔已退款、19 笔已取消。前四类合计 206 笔计入销售额，退款按审核通过日统计。72 位买家中有老客复购和陆续注册的新客。商品页累计销量可含期初数据，与 30 天报表分开。
- **个人体验**：每次新建访客有 4 笔私有历史（待收货、已完成、售后中、已退款），以及地址、购物车、体验券、消息、积分、收藏和浏览足迹。新访客未提交订单时后台共可见 244 笔，前台仅 4 笔。提交后可查看待支付状态，禁止支付。旧访客无需强制下线，退出并重新体验即可获得新快照。聊天记录、购物车、订单、本地 AI 查单均不向其他访客开放。
- **演示库边界**：预留用户 ID `-72…-1`、不可登录的岗位样例 `-203…-201`、券 ID `-72…-1` 和 `-103…-101`、秒杀活动 ID `-3…-1`。临时访客由数据库分配正 ID。公共样例必须同时符合保留范围和 `demo_guest` 标记。初始化以数据库行锁串行化，历史数据在同一事务中提交；冲突时应检查日志与备份，不要删除数据卷。每天北京时间 00:05 及重启时按整天平移公共交易日期，保持近 30 天视图，不累加订单或动访客数据。仅关闭种子开关不会删除已有数据。

#### 55 张表的数据来源

| 范围 | 涉及表与来源 |
| --- | --- |
| 买家、商品 | `user`、`account_version`、`demo_guest`、`user_address`、`shop_image`、`category`、`product_spu`、`product_sku`；`cart` 和 `product_mark` 随一键体验创建。 |
| 交易履约 | `orders`、`order_item`、`order_benefit`、`payment`、`stock_record`、`shipment`、`refund_request`。模拟支付不发起外部回调，历史库存流水不重复扣减当前库存。 |
| 营销与口碑 | `home_banner`、`coupon_campaign`、`user_coupon`、`reward_account`、`reward_ledger`、`flash_sale`、`flash_request`、`review`、`review_management`。三场秒杀分别展示已结束、进行中、待开始；历史请求不进队列。 |
| 消息与管理 | `shop_message`、`message_read`、`message_outbox`（已投递终态）、`shop_settings`、`staff_role`、`operation_log`（初始化记录）；`login_event` 仅记录实际创建的临时身份，随访客清理。 |
| 客服与导购 | `ai_settings`、`ai_routing`、`ai_prompt`、`ai_agent`、`ai_agent_version`、`ai_chat_session`、`ai_chat_message`、`ai_chat_card`、`ai_chat_feedback`、`ai_agent_trace`、`ai_agent_execution`、`ai_cart_plan`。示例使用本地结算工具，保存真实耗时和模拟的放弃加购决策，AI 中心可查看摘要。保留已设置的客服提示词和路由，初始化不调用外部模型。 |
| 知识库 | `knowledge_base`、`knowledge_document`、`knowledge_chunk`、`knowledge_index`、`knowledge_vector`、`ai_rag_config`、`ai_chat_source`、`ai_rag_log`。独立的《访客须知》以本地字频向量 + BM25 运行一次检索并留存引用；该库和向量配置禁用，绝不替换已发布的线上 RAG，也不冒充云端 Embedding。 |
| 真实调用与授权 | `ai_invocation` 由实际模型请求产生，不能拿模拟流水充当消耗；`ai_agent_store` 是向买家开放指定版本的授权表，不能为了填表自动发布。默认访客站保留只读工具和离线试算，不自动开放自主导购。 |

#### 已部署服务器升级

升级时必须同时更新 API 与前端。确认 `.env.showcase` 两个开关均为 `true` 后，在仓库根目录运行：

```bash
git pull --ff-only origin main
docker compose -p mall-showcase --env-file .env.showcase up -d --build api web
docker compose -p mall-showcase --env-file .env.showcase logs --tail=100 api | grep 'Showcase history ready'
```

用 `GET /api/products?pageSize=30` 的 `data.total` 查看总数；`pageSize=3` 只会返回最多三条记录。用 `GET /api/products?categoryId=13&kind=头戴式` 验证筛选，标准目录应返回 3 款。

使用[只读检查脚本](../deploy/check-showcase.sql)列出 55 张表的行数，核对公共交易数据，不显示密码、地址和聊天正文。命令中的变量由 MySQL 容器读取，不需要把数据库密码写到终端历史中：

```bash
docker compose -p mall-showcase --env-file .env.showcase exec -T mysql \
  sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql --default-character-set=utf8mb4 -u"$MYSQL_USER" "$MYSQL_DATABASE"' \
  < deploy/check-showcase.sql
```

标准库 `sample_buyers=72`、`sample_orders=240`、`paid_days=30`、`paid_orders=206`、`refunded=15`，支付和积分差异、待执行任务均为 0。表总行数还会包含当前访客和过往操作，不等同于公共样例数。数据库升级前先备份；不能重跑 `schema.sql`。
