# E4 · 接口限流与 AI 额度

[项目首页](../README.md) · [启动方式](setup.md) · [AI 配置](ai.md) · [隔离验证](development.md)

## 如何演示

1. 超级管理员打开[系统日志 → 服务保护](http://localhost:5174/admin/#/logs?tab=protection)，记录「全站模型请求」和当前并发。页面只读，不显示账号、IP、问题或凭据。
2. [买家端](http://localhost:5173/)登录后打开客服。输入「我现在有什么订单？」可验证本地查询，**不需要模型**，不会消耗 AI 日额度。刷新后台看计数。提问频率用尽时仍能从「我的订单」页面查询。
3. 如果已配置模型，可在普通客服问「推荐耳机」，或选择已开放的导购执行一次搭配。买家剩余轮数减一；后台模型请求可能增加多次。该步骤会产生真实模型用量，纯本地验收请使用下方隔离测试。
4. 用两个标签页登录同一账号，在一个对话还在生成时再发起另一个 AI 请求，默认会提示等待。拒绝不会另扣一次日额度。关闭聊天或网络中断后，服务端感知取消可能有延迟。

## 默认值与调整

E3 升级到 E4 不需要改表。Compose 通过 [.env.example](../.env.example) 中各变量配置；手动启动或 Windows 演示在启动进程前传同名环境变量。变更需要重启 API，多实例配置和时钟须一致。Windows 演示使用独立临时 Redis，重启后计数可能重置，不能作为线上账本。

| 变量 | 默认值 | 范围 |
| --- | ---: | --- |
| `MALL_GUARD_LOGIN` / `MALL_GUARD_REGISTER` | 15 / 5 | 同一来源 IP 每分钟登录 / 注册 |
| `MALL_GUARD_READ` / `MALL_GUARD_WRITE` | 300 / 90 | 每账号每分钟查询 / 其他写操作；未登录按 IP |
| `MALL_GUARD_ORDER` / `MALL_GUARD_FLASH` | 10 / 20 | 每账号每分钟创建订单 / 参与秒杀，跨活动共享 |
| `MALL_GUARD_CALLBACK` / `MALL_GUARD_PROBE` | 300 / 6 | 每 IP 每分钟支付回调 / 每管理员每分钟模型测试 |
| `MALL_AI_REQUESTS_PER_MINUTE` | 10 | 每账号每分钟提问，含本地查单；聊天 POST 同时受通用写入频率约束 |
| `MALL_GUARD_DAILY` | 20 | 每账号每天获准进入 AI 流程的轮数，包含普通客服、导购和知识检索 |
| `MALL_GUARD_PERSONAL` / `MALL_GUARD_PARALLEL` | 1 / 6 | 每账号 / 全站同时执行的 AI 对话数，不是模型供应商的连接数 |
| `MALL_GUARD_OUTBOUND` | 600 | 全站每天准备发往模型的请求上限，包括后台测试和向量索引 |

日上限可设为 0，其他上限须为正整数。例如在 PowerShell 临时设置 `$env:MALL_GUARD_OUTBOUND='0'`，再运行 `python -X utf8 deploy/demo.py`，可以在不访问模型的模式下演示查单和额度提示。下次启动前用 `Remove-Item Env:MALL_GUARD_OUTBOUND` 取消覆盖。

## 一次请求如何计数

- [GuardConfig](../mall/src/main/java/com/yourname/mall/config/GuardConfig.java) 在 Spring Security 认证和授权后按 MVC 路由模板分组，跳过预检和异步二次派发。[RequestLimits](../mall/src/main/java/com/yourname/mall/module/guard/service/RequestLimits.java) 用 Redis Lua 原子计数，首次请求开启 60 秒窗口，拒绝不会延长有效期。固定窗口边界允许短时突发；这不是滑动窗口或网关级流量清洗。Redis 异常时短暂改用 Caffeine 本机窗口，多个实例的降级计数不共享，切换期间可能多放行。
- [ChatService](../mall/src/main/java/com/yourname/mall/module/ai/service/ChatService.java) 在会话归属、身份及导购版本校验后区分本地查单、清单复核和 AI 路径。仅 AI 路径在执行检索或生成前申请准入。日额度按北京时间零点更新，**按准入而非成功回答计数**。进入流程后的检索未命中、生成失败、超时或取消不退还；因此未必和成功消息数相等。
- [AiGuard](../mall/src/main/java/com/yourname/mall/module/guard/service/AiGuard.java) 用 Lua 一次检查个人轮次、全站剩余请求、个人和全站并发，再登记两份带同一随机标识的有序集合租约并增加个人轮数。正常结束、异常和取消按标识释放；进程退出遗留的租约 180 秒后可回收。并发集合不按日分桶，跨午夜的对话仍占名额。该机制依赖当前的对话超时约束，延长运行时间时需要同步调整租期或增加续租。
- 全站次数在模型调用前另做原子扣减，不在会话开始时一次性预留整轮。普通客服和连接测试的流式客户端在 WebClient 过滤器中计数，包括自动工具续轮和备用模型。导购每次 `AgentModel.next`、向量检索/构建每批 `EmbeddingService.embed` 各计一次。剩余额度不足以执行下一步时停止，不拼接另一家模型答案。拒绝不会增加外呼计数，已预扣的失败尝试不退还。无法核对 Redis 时拒绝付费路径；不影响本地查单，不保证秒杀等依赖 Redis 的功能可离线运行。

## 接口和观测

`GET /api/ai/quota` 只返回登录者的轮次上限、剩余轮次和全站是否仍有额度。`GET /api/admin/protection` 仅超级管理员可用。全站模型请求和当前对话数来自 Redis；拦截次数、异常和降级次数是**当前进程**启动以来的累计值，不能直接当作全站总数。共享数据不可读时显示 `—`，不把未知当成 0。

限频、日额度和并发不足在流开始前返回 HTTP 429（业务码分别为 1007 / 7002、7004、7005），无法核对 AI 额度返回 503 / 7006。响应含 `Retry-After` 秒数；并发等待时间仅为重试建议。SSE 已开始后用 `failure` 事件结束，不伪造 `done`，不自动重试。

## 验证与部署边界

运行 `python -X utf8 -u tests/verify.py --full --offline`（首次需准备构建依赖）。[HTTP 回归](../tests/smoke.py)和[隔离启动器](../tests/run.py)仅使用临时 MySQL、Redis 和模拟模型。为同一台机器上的批量造数调高部分普通接口上限，并把全站并发设为 1 以验证跨 JVM 争用。检查被拒绝的请求不会扣日额度，工具续轮不能越过最后一次外呼额度，Redis 故障时本地查单仍能工作。

这是**请求次数保护，不是金额硬上限**。计数可能因 Redis 丢失、淘汰、备份恢复而重置；不同模型、输入长度和输出长度的费用不同。公网演示前应配置独立环境、供应商侧预算和告警，保留 Redis 持久化，落实访客隔离和后台只读。Compose 内的 Nginx 会覆盖转发地址，由内网 API 解析可信反代来源。不要把接受转发头的 API 直接暴露公网。外面另有代理时，需明确可信链路并核对访问来源，避免所有访客共用一个 IP 桶。
