# C1 · 智能体管理与版本发布

[项目首页](../README.md) · [架构](architecture.md) · [验收命令](development.md) · [后续路线](roadmap.md)

超级管理员打开 **AI 管理中心 → 智能体管理**。已有 B5 数据库先按[升级说明](setup.md)追加迁移。空列表是正常的：模板只填充表单，不自动写库、不创建账号。

六个只读工具现已接入，见 [C2 · 工具中心](tools.md)。C1 旧版本不会自动获得新增权限。

## 三分钟演示

1. 选择「小优 · 智能导购」，核对角色提示词、对话模型和商品搜索权限。没有可用模型时可保存无模型草稿，不能发布或调试。不要把密钥或个人信息写进提示词。
2. 点「调试草稿」，输入「耳机」试搜。检查的是模型和知识引用、工具权限；商品通过本地只读查询返回。**不向模型发送提示词，不验证密钥和模型连通性，不检索知识正文，不产生模型费用。**
3. 保存草稿 → 发布 V1 → 启用 → 调试。已发布调试根据智能体 ID 和预期版本从服务端读取配置，拒绝旧版本请求。启用不等于开放；如需接入买家端，请按[多步导购](guide.md)单独开放当前版本。
4. 编辑草稿，取消商品搜索并保存。此时卡片标注「草稿有改动」，调试 V1 仍能搜索。发布 V2 后不再显示商品搜索，其他已授权工具不受影响，服务端也会拒绝 V2 的试搜请求。
5. 点「版本」→ 回滚至 V1。新版本 V3 重新允许搜索，但草稿仍保留 V2 的内容；旧版本可查。去「操作日志」按「智能体」筛选。停用后才允许删除，删除为逻辑删除，历史记录不会被物理清除。

## 源码阅读顺序

- [管理页](../mall-admin/src/agent/AiAgents.vue) 与 [编辑抽屉](../mall-admin/src/agent/AgentEditor.vue)：表单复制草稿而非直接改卡片，失效模型或索引必须重新选择或清除，不自动跟随新的默认值。
- [AgentController](../mall/src/main/java/com/yourname/mall/module/agent/controller/AgentController.java)：`/api/admin/agents` 继承 `ADMIN` 权限；`/preview` 接收草稿，`/{id}/debug` 接收发布版本号及可选的工具调用（兼容旧版关键词）。两个入口都不允许指定用户、任意方法或第三方地址。
- [AgentBindings](../mall/src/main/java/com/yourname/mall/module/agent/service/AgentBindings.java)：只接受启用的 CHAT 配置，引用由配置 ID 和地址、模型名的摘要组成，换密钥不改变引用。快照不复制端点或密钥，也不冻结模型后台的其他调参。知识库只允许当前公开、可用且有可查片段的索引 ID；关闭公开、重建索引或模型失效时阻止调试和再次发布，不能取另一个索引替代。引用的是索引而不是知识正文副本。
- [AgentService](../mall/src/main/java/com/yourname/mall/module/agent/service/AgentService.java) → [AgentMapper](../mall/src/main/java/com/yourname/mall/module/agent/mapper/AgentMapper.java) → [增量 SQL](../mall/src/main/resources/db/phase4c1.sql)：`ai_agent.revision` 表示管理操作修订号，`published` 表示最近发布版本，两者不能混用。写操作先锁定智能体行并核对修订号，再更新配置并写审计日志。`ai_agent_version` 以 `(agent_id, version)` 为主键，应用只追加快照，回滚用 `restored_from` 记录来源。日志仅含操作人、操作、编号及版本等信息。
- [集成测试](../tests/smoke.py)：搜 `agent_center` 和 `agent_invalidated`。完整测试通过 `python -X utf8 -u tests/verify.py --full --offline` 执行，**不要单独运行 smoke.py**。

## 管理与执行的区别

步骤数、累计输出 Token 数和超时用于限制买家端导购，见 [C3 · 多步执行](guide.md)。后台工具调试仍为单次本地调用。当前适合少量管理员配置，列表加载全部未删除草稿，历史按每页 10 个版本加载。
