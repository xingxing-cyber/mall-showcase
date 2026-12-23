# 架构与源码导读

[项目首页](../README.md) · [技术问答](interview.md) · [工程审查与路线图](roadmap.md)

## 部署边界（当前）

```mermaid
flowchart LR
  buyer[买家 Vue] --> web[Nginx 或 Vite 代理]
  admin[运营 Vue] --> web
  web -->|HTTP / SSE| api[Spring Boot 单体 API]
  api --> db[(MySQL)]
  api --> local[Caffeine 本机资料缓存]
  local --> redis[(Redis)]
  api --> redis
  api -.可选站内通知.-> mq[(RabbitMQ)]
  api -.商品工具与问答.-> chat[可选聊天模型]
  api -.文档片段和检索问题.-> embed[可选向量模型]
```

本地开发和 Windows 演示用两套 Vite 代理；Compose 将两个前端静态包交给 Nginx，`/api/` 转到 `api:8080`。`proxy_buffering off` 使流式文本不必等整个响应结束。Java 服务使用同一业务数据库，没有独立向量数据库或 Python 推理服务。站内通知可选接入 RabbitMQ。Python 负责演示编排与测试，不在用户请求链路中。

| 数据 | 处理位置 | 边界 |
| --- | --- | --- |
| 订单、支付、库存流水、会员权益 | MySQL，Service 事务 | 改状态带原状态条件；卡片不是授权凭证 |
| 商品详情文案、图片与规格 | Caffeine → Redis → MySQL | 每次从 MySQL 核对资料版本与交易字段，缓存不用于结算 |
| 下单防重、超时队列与扫描锁、AI 频控 | Redis | 不作为订单最终状态依据；Redis 键不随 MySQL 事务回滚 |
| 会话、引用关系、工具命中的 SKU、买家反馈 | MySQL | 重新读历史会话时检查归属和引用可见性；文字答案是历史快照 |
| 知识原文、片段、索引、向量 | MySQL 存储，Java 检索 | 当前每库最多 5000 片；本地遍历计算相似度，不是近似最近邻索引 |

## 交易：防重、库存与超时

```mermaid
stateDiagram-v2
  [*] --> Pending
  Pending --> Paid: 模拟支付
  Pending --> Cancelled: 买家取消或支付超时
  Paid --> Shipped: 发货
  Shipped --> Completed: 确认收货
  Paid --> Reviewing: 申请售后
  Shipped --> Reviewing: 申请售后
  Completed --> Reviewing: 收货后未满七天申请
  Reviewing --> Refunded: 审核通过
  Reviewing --> Paid: 驳回且原为待发货
  Reviewing --> Shipped: 驳回且原为待收货
  Reviewing --> Completed: 驳回且原为已完成
```

1. [OrderService.create](../mall/src/main/java/com/yourname/mall/module/order/service/OrderService.java) 用用户 ID 和幂等令牌做 10 分钟的 Redis 防重复提交。校验地址归属，按 SKU ID 排序执行带价格和库存条件的扣减。订单、明细、占用流水、用券与积分在一个数据库事务内完成。防重键不是永久业务唯一键，失败重试不能假定同一令牌立刻可用。
2. 支付截止时间写入订单。Redis ZSet 保存到期时间，写入失败不阻断下单。[OrderTimeoutService](../mall/src/main/java/com/yourname/mall/module/order/service/OrderTimeoutService.java) 先尝试取得扫描锁，再处理到期队列和数据库补扫。补扫能覆盖漏入队，**不等于整个 Redis 不可用时仍能正常调度**。
3. 取消与支付竞争时以数据库条件更新为准。库存流水从占用中改为已释放成功后才加回库存。支付成功的流水已消耗，不走取消路径。
4. [AfterSaleService](../mall/src/main/java/com/yourname/mall/module/order/service/AfterSaleService.java) 保存申请前的订单状态，按订单及申请编号审核，拒绝旧申请重复处理。发货后需商家确认退货已入库。通过后执行模拟退款、库存与权益处理；拒绝则恢复申请前状态。

## 客服：三种请求共用一个对话入口

```mermaid
flowchart TD
  q[登录用户提问] --> auth[限频与会话归属校验]
  auth --> route{请求分类}
  route -->|本人查单| local[本地查询订单快照]
  route -->|商品或普通对话| llm[主模型 / 备用模型]
  route -->|已开启知识引用的规则问题| plan[多轮意图补全与混合检索]
  plan -->|命中| llm
  plan -->|缺少依据| fallback[澄清或提示联系商家]
  llm <-->|仅公开商品信息| tools[searchProducts]
  llm --> save[完整问答对与关联数据落库]
  local --> save
  fallback --> save
  save --> done[完成事件与卡片]
```

- **请求与输出**：[ChatController](../mall/src/main/java/com/yourname/mall/module/ai/controller/ChatController.java) 支持一次性和 SSE 响应。[ChatService](../mall/src/main/java/com/yourname/mall/module/ai/service/ChatService.java) 在切换线程前取得用户身份。模型等待不占用数据库事务；已输出正文后不切换备用模型，避免拼接两份答案。
- **查单**：[OrderInquiry](../mall/src/main/java/com/yourname/mall/module/ai/service/OrderInquiry.java) 在本地查询本人最近订单。查单问答使用单独角色写入历史，不进入模型的最近 20 条普通消息。路由是规则判断，不是对任意自由文本的隐私过滤；不要在对话里填写个人敏感信息。
- **检索**：[RagPlan](../mall/src/main/java/com/yourname/mall/module/ai/service/RagPlan.java) 最多回看 6 个买家问题，生成最多 3 个本地检索方向。它们共享本轮问题的向量和索引扫描。[KnowledgeRanker](../mall/src/main/java/com/yourname/mall/module/knowledge/service/KnowledgeRanker.java) 结合关键词和向量结果；[RagService](../mall/src/main/java/com/yourname/mall/module/ai/service/RagService.java) 检查发布配置、选片并记录检索结果。停用引用不撤回已保存的回答文字。
- **工具**：[ShoppingTools](../mall/src/main/java/com/yourname/mall/module/ai/service/ShoppingTools.java) 每次模型尝试创建独立实例，最多查 4 次；只返回在售、有货、满足预算的规格。由数据库查询结果生成 SKU 关联，不从生成文本解析动作。
- **历史和卡片**：[ChatHistory](../mall/src/main/java/com/yourname/mall/module/ai/service/ChatHistory.java) 在成功完成后成对写入消息，读取时批量装配卡片与仍可见的引用。[SSE 解析](../mall-shop/src/api/chat.js) 按 `delta` 追加正文，收到 `done` 才展示缓存的 `sources` / `meta`。[商品卡](../mall-shop/src/components/chat/ChatCards.vue) 由买家选择与点击，复核价格后调用购物车接口，不是模型执行写入。

## 智能体管理（C1）

[管理端](../mall-admin/src/agent/AiAgents.vue) → `AgentController` → `AgentService` → `AgentMapper`。`AgentBindings` 从现有模型和知识服务筛选可用引用，`AgentService` 在事务里维护草稿、发布快照与操作日志。调试入口仅执行本地只读查询，和买家端 `ChatService` 相互独立。见[版本生命周期、校验规则和演示](agents.md)。

## 只读工具注册表（C2）

[工具调试入口](../mall/src/main/java/com/yourname/mall/module/agent/service/AgentDebugService.java) 用当前登录身份和当前请求的授权范围调用 [ToolRegistry](../mall/src/main/java/com/yourname/mall/module/agent/service/ToolRegistry.java)。注册表从 Spring 收集类型化工具 Bean，生成输入描述，校验参数，开启只读事务并返回耗时和执行结果。[工具中心](tools.md) 可手动串联搜索、选品、查券与组合试算，不需要模型。普通客服的工具集合不变。

## 买家导购（C3）

```mermaid
flowchart LR
  input[买家显式选择版本] --> route[ChatService]
  route -->|查单或规则| local[本人订单或公开知识]
  route -->|选品| engine[AgentRunner]
  engine -->|有效版本与授权工具| model[AgentModel]
  model -->|调用建议| gate{参数、权限、限额与来源}
  gate -->|通过| services[ToolRegistry + 只读业务服务]
  services -->|受限结果| engine
  services -->|step| ui[买家 SSE]
  gate -->|拒绝| stop[停止原因]
  engine -->|完成| save[问答与执行摘要]
  stop --> save
  save --> ui
```

[执行规则和演示](guide.md)。每次任务的中间状态只在请求内保留，`ai_agent_store` 绑定当前对外版本，`ai_agent_trace` 按回复关联脱敏摘要。支持历史查看，不支持任务恢复或自动写入。

## 买家确认与购物车事务（C4）

`AgentRunner` 返回试算明细 → `ChatHistory` 保存问答和 `ai_cart_plan` → 买家核对 [CartPlan.vue](../mall-shop/src/components/chat/CartPlan.vue) → `CartPlanController` → `CartPlanService` 锁定本人任务 → `CartService` 复核整组后写购物车 → 同事务落终态。只有应用确认接口能执行清单，不把它注册成模型工具。详见[加购确认和幂等](cart-confirmation.md)。

## 导购执行追踪（C5）

`AgentModel` 在调用结束时复用 `AiUsage` 的同一份计量数据。`AgentRunner` 按请求收集模型事件和实际执行过的工具事件。`ChatHistory` 在保存回复的事务内写入 `ai_agent_trace` 和 `ai_agent_execution`，后者通过外键随回复摘要删除。清单复核另存原清单编号，便于多次追问后查看同一次加购决定。

后台通过 `ExecutionController → ExecutionService → ExecutionMapper` 分页查询，按当前时间计算待确认清单是否已过期。列表只返回摘要，详情返回有序事件。买家 SSE 和历史接口仍使用原摘要。详见[追踪使用说明](executions.md)。

## 版本成本与规则评测（C6）

`QualityController → QualityService → QualityMapper`。只读事务内读取同一智能体的发布快照和同一截止时间的任务样本，复用 `ExecutionService` 的逐轮计量逻辑。两个版本各取最新 1000 条导购任务，额外读取一条判断是否截断。按原试算编号汇总清单，排除 `CART_REVIEW`。不向浏览器发送明细、买家信息或快照中的提示词。

`GuideBenchmark` 按固定计划检查工具与步数，调用 `AgentRunner.budgetOf`、`BenefitService.settle` 和 `PricingTools.estimate` 核对金额与预算。离线检查和历史表现分开呈现，详见[指标与限制](quality.md)。

## 异步站内通知（E1）

秒杀成单、发货、退款审核和定向发券在业务事务中写入 `message_outbox`。提交后 `DeliveryTask → DeliveryDispatcher` 领取有限租约，走本地通道或 `RabbitPublisher → RabbitInbox`。两条路径都调用 `DeliveryService.consume`，以事件行锁保护站内信写入和任务完成。确认消息可能迟到，所以发布方按租约条件回写，不能覆盖消费结果。详见[状态与恢复机制](delivery.md)。

## 限时秒杀（E2）

`FlashController → FlashService → FlashGate / FlashMapper` 负责报名，Redis Lua 对活动名额做短期原子预扣，数据库条件更新与唯一键负责最终受理。`FlashTask → FlashWorker → OrderService` 异步成单，复用普通订单的库存流水、支付、超时与售后。报名和成单是两个事务，中间由 MySQL 请求表衔接；RabbitMQ 可选，仅负责成单后的站内通知。详见[场景、状态与故障恢复](flash-sales.md)。

## 商品缓存（E3）

`ProductController → ProductService → ProductCache`。先用 `ProductSpuMapper.live` 做一次轻量查询，确定可售性、版本和交易字段。按 `(商品 ID, 资料版本)` 查本机 Caffeine、共享 Redis，最后通过 `ProductContentReader` 读取静态资料。`CatalogService` 修改资料时在同一事务内推进版本；旧缓存不再被新查询选中。库存和销量变化无需逐个通知所有实例，也不驱逐仍然有效的商品文案。详见[一致性与故障边界](product-cache.md)。

## 接口与 AI 服务保护（E4）

认证授权后，MVC 拦截器按路由模板及账号或来源 IP 选择分钟窗口。普通接口限流在 Redis 故障时退回本机。聊天在本地查单、清单复核分流后，进入 AI 路径前原子校验个人轮次和并发；外部模型请求在每次发送前另扣全站额度，包括 Spring AI 自动工具续轮、Agent 推理及向量批次。无法核实额度时不调用模型。见[实现、参数和故障边界](protection.md)。
