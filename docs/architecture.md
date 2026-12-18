# 架构与源码导读

[项目首页](../README.md) · [技术问答](interview.md) · [工程审查与路线图](roadmap.md)

## 部署边界（当前）

```mermaid
flowchart LR
  buyer[买家 Vue] --> web[Nginx 或 Vite 代理]
  admin[运营 Vue] --> web
  web -->|HTTP / SSE| api[Spring Boot 单体 API]
  api --> db[(MySQL)]
  api --> redis[(Redis)]
  api -.商品工具与问答.-> chat[可选聊天模型]
  api -.文档片段和检索问题.-> embed[可选向量模型]
```

本地开发和 Windows 演示用两套 Vite 代理；Compose 将两个前端静态包交给 Nginx，`/api/` 转到 `api:8080`。`proxy_buffering off` 使流式文本不必等整个响应结束。Java 服务使用同一业务数据库，没有独立向量数据库、消息队列或 Python 推理服务。Python 负责演示编排与测试，不在用户请求链路中。

| 数据 | 处理位置 | 边界 |
| --- | --- | --- |
| 订单、支付、库存流水、会员权益 | MySQL，Service 事务 | 改状态带原状态条件；卡片不是授权凭证 |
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

[工具调试入口](../mall/src/main/java/com/yourname/mall/module/agent/service/AgentDebugService.java) 用当前登录身份和当前请求的授权范围调用 [ToolRegistry](../mall/src/main/java/com/yourname/mall/module/agent/service/ToolRegistry.java)。注册表从 Spring 收集类型化工具 Bean，生成输入描述，校验参数，开启只读事务并返回耗时和执行结果。[工具中心](tools.md) 可手动串联搜索、选品、查券与组合试算，不需要模型。未改变上述买家聊天的工具集合。

## 下一步：将配置接入执行器（尚未实现）

```mermaid
flowchart LR
  input[用户目标] --> engine[受限任务执行器]
  config[固定版本的 Agent 配置] --> engine
  engine --> gate{工具权限与参数校验}
  gate -->|拒绝| stop[明确结束原因]
  gate -->|读| services[现有业务 Service]
  gate -->|写| confirm[用户确认与再次校验]
  confirm --> services
  services -->|受限结果| engine
  engine --> events[脱敏步骤事件和任务状态]
```

下一步让执行器调用现有商品查询和价格试算工具。模型可以提出调用请求，但身份、价格、库存、会员权益和授权均由 Java 服务确定。只记录动作、结果摘要、耗时和错误类别，不存模型内部推理过程。不在执行器中复制计价规则，不让模型生成任意 SQL、任意地址或类名交给服务端执行。
