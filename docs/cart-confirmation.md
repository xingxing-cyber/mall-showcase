# C4 · 买家确认后整组加购

[项目首页](../README.md) · [导购配置](guide.md) · [升级说明](setup.md) · [隔离回归](development.md)

## 从一次试算开始

1. C3 数据库追加 `phase4c4.sql`。Windows 本机演示按清单自动执行增量迁移。此前的旧消息不会自动得到加购权限。
2. 登录商城，打开智能客服，选择一个已对买家开放的导购。问「总预算6500元，搭配一台笔记本和一副耳机，算上运费够吗？」。只要导购完成了实际试算，回答下方就有服务端生成的清单。只有商品搜索结果时，仍是原来的单品卡。
3. 核对商品、规格、单价和追加数量。也可以紧接着说「这个搭配不错，帮我加入购物车吧」。这类简短追问由本地服务把原清单展示在最新回复下，不会重跑模型、重置时限或创建第二份任务。**说“确认加购”也不等于点击确认。** 如果中间已经换了话题，请重新指定商品并试算。
4. 点「确认加购」或「不加了」。默认有效期 5 分钟，服务端属性 `mall.agent.cart-plan-seconds` 可在 1–1800 秒之间设置。购物车已有相同规格时追加数量并勾选，不替换原数量。商品小计按单价乘以数量，不含优惠及运费；不锁库存、不领券、不扣积分、不下单。实际交易金额在结算时重新计算。
5. 请求结果不确定时点「查询处理结果」，也可重新打开历史会话。查看的是该次操作的结果，不是购物车当前状态；之后从购物车删除商品不会让旧清单再次可执行。

## 接口与事务

- [AgentRunner](../mall/src/main/java/com/yourname/mall/module/agent/service/AgentRunner.java) 只返回被选中的真实试算行。工具注册表不向模型提供购物车写方法。[ChatHistory](../mall/src/main/java/com/yourname/mall/module/ai/service/ChatHistory.java) 将消息、摘要和清单在同一事务内保存，`meta.cartPlan` 随 SSE `done` 提交。清单只记录商品快照和归属，不保存密钥、模型推理、券或积分余额。
- [CartPlanController](../mall/src/main/java/com/yourname/mall/module/agent/controller/CartPlanController.java) 提供 `GET /api/ai/cart-plans/{id}`、`POST /api/ai/cart-plans/{id}/confirm` 和 `POST /api/ai/cart-plans/{id}/decline`。决策请求无正文或 `{}`，不允许改商品行，用户身份来自登录态。其他用户查询、决策均返回“清单不存在”。
- [CartPlanService](../mall/src/main/java/com/yourname/mall/module/agent/service/CartPlanService.java) 以原试算回复 ID 为任务主键，按本人和主键执行 `SELECT ... FOR UPDATE`。已处理的任务直接返回原终态。只有待处理、未过期的清单可以执行。相同会话新报价替换旧待办；撤下、停用、回滚或重新发布时同事务撤销该导购的待办。重新开放不会恢复已撤销任务。
- [CartService](../mall/src/main/java/com/yourname/mall/module/cart/service/CartService.java) 在同一数据库事务里按 SKU 排序锁定购物车行，再锁定并复核商品可见性、规格、属性、单价、试算时库存和合并后数量。即使库存仍够，库存数变化也要求重新试算。写入前再次检查过期时间。全部通过才追加；异常时购物车与任务状态一起回滚。确认和拒绝并发时以先提交的决策为准。
- 持久化终态为 `ADDED`、`DECLINED`、`CHANGED`、`STOCK_CHANGED`、`REVOKED`、`REPLACED` 或 `EXPIRED`。查询时依据时钟直接识别过期，终态在决策或撤销、替换时写入，不需要定时任务。幂等范围是**同一份清单**，重新试算并明确确认属于新的操作。

## 怎么验证

运行 `python -X utf8 -u tests/verify.py --full --offline`。隔离用例 [cart_plans](../tests/smoke.py) 使用模拟模型、独立数据库和两种临时文具规格，验证六路并发确认、确认与拒绝竞争、跨用户隔离、同一清单追问、过期、改价、规格变化、库存变化、下架和撤回。前端测试覆盖不完整事件、伪造字段和同一清单的展示位置。未实现自动下单、支付、退款或跨进程恢复模型执行。
