# C2 · 工具中心与组合报价

[项目首页](../README.md) · [智能体管理](agents.md) · [验证命令](development.md) · [后续路线](roadmap.md)

## 先试一次预算搭配

超级管理员打开 **AI 管理中心 → 智能体管理 → 工具中心**。独立调试不需要模型、知识库或已发布智能体。无需新增数据库迁移。

1. 点「结算试算 → 填入演示组合 → 运行」。示例只填入初始演示库的 SKU #5、#3 各一件和 6500 元预算，**不会写入价格或修改运费**。商品已被修改时以实际结果为准。
2. 初始单价 5999 元和 499 元，普通会员、不用券和积分时商品合计 6498 元。若当前运费为 6 元，实付 6504 元，超预算 4 元；免运费时符合预算。隔离回归自动覆盖两种运费及刚好等于预算的情形，不需要为了演示修改实际商城设置。
3. 自选商品时先搜「耳机」并点「选择规格」，再搜「笔记本」选择另一款。切换到商品对比、可用优惠券或结算试算，会保留本次选品。优惠券只查**当前登录管理员本人**已领、有效且满足会员价门槛的券，没有时返回空列表。点「带入试算」只是填入券 ID，不进行核销。关闭面板即丢弃选品。
4. 在草稿或已发布版本的「调试」中，仅显示该配置允许的工具。旧草稿和旧发布版本不会自动扩权；需要在编辑草稿时勾选、保存并重新发布。独立调试是单独的管理员权限，不能用来证明某个版本拥有权限。

## 六个工具的输入

| 标识 | 示例参数 | 结果与边界 |
| --- | --- | --- |
| `searchProducts` | `{"keyword":"笔记本","maxPrice":6000}` | 关键词必填，可选单价上限。最多 5 个在售有货商品，仅列出符合过滤条件的规格。 |
| `getProductDetail` | `{"spuId":3}` | 商品名、简介及各 SKU 的规格、价格、库存，含缺货规格。 |
| `checkStock` | `{"skuId":5,"quantity":2}` | 可售库存与是否充足。数量默认 1，不锁库存。 |
| `compareProducts` | `{"skuIds":[5,6]}` | 保持输入顺序，按 2 至 4 个不同规格比较，列出与最低单价的差值。 |
| `getAvailableCoupons` | `{"items":[{"skuId":5,"quantity":1}]}` | 返回可用券总数和按节省金额降序排列的前 10 张，不自动领券。 |
| `calculateOrderPrice` | `{"items":[{"skuId":5,"quantity":1},{"skuId":3,"quantity":1}],"budget":6500}` | 可选 `couponId`、`points` 和 `budget`。不自动用券或积分。金额单位元，未设预算则不做预算判断。 |

组合包含 1 至 10 个不同 SKU，每种 1 至 99 件。拒绝重复、失效、下架或库存不足的规格。试算不承诺最终成交价格，仍需下单时核验。

## 源码阅读路线

- [CatalogTools](../mall/src/main/java/com/yourname/mall/module/agent/service/CatalogTools.java) 和 [PricingTools](../mall/src/main/java/com/yourname/mall/module/agent/service/PricingTools.java)：每个 `ReadTool<I,O>` 是一个 Spring Bean，声明标识、描述、参数类型和处理函数。新增工具无需在调度器里增加分支。新角色模板只默认授权已明确列出的工具。
- [ToolRegistry](../mall/src/main/java/com/yourname/mall/module/agent/service/ToolRegistry.java)：启动时按名称收集 Bean，重名拒绝启动。Spring AI 从 [Java 入参](../mall/src/main/java/com/yourname/mall/module/agent/dto/ToolInputs.java) 生成 JSON Schema。实际调用仍要验证工具权限、严格的字段类型、嵌套约束及业务可用性。成功或失败都返回工具名、状态、业务码、消息、执行耗时和输出。耗时不含浏览器网络时间。
- [AgentDebugService](../mall/src/main/java/com/yourname/mall/module/agent/service/AgentDebugService.java)：`POST /api/admin/agents/tools/test` 接收 `{tool, arguments}`；`/preview` 和 `/{id}/debug` 将其放入 `call` 字段，授权分别来自已校验的草稿和服务端的发布快照。所有入口只允许超级管理员。身份不从工具参数读取，不把账户余额、地址或其他用户的券交给工具调用方。
- [OrderService.quoteSelection](../mall/src/main/java/com/yourname/mall/module/order/service/OrderService.java) 与现有结算共用商品快照和 `BenefitService.preview`，由数据库读取单价，Java 使用 `BigDecimal` 计算优惠及运费。每次调用只读，后续调用重新校验；不将购物车、订单创建、支付或发券方法注册为工具。
- [调试面板](../mall-admin/src/agent/ToolRunner.vue) 只传当前工具声明的字段，[测试](../tests/smoke.py) 搜索 `agent_tools`、`agent_center`，按[开发文档](development.md)运行完整回归。

**阶段边界**：这些调用由管理员手动触发，不经过外部模型；没有自动规划、循环执行、后台写操作或完整任务追踪。原买家客服仍使用原有的单一商品搜索工具。不要将手动调试描述成已完成自主导购。
