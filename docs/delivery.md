# E1 · 可靠站内通知

[项目首页](../README.md) · [升级顺序](setup.md) · [开发与回归](development.md)

## 本地体验

升级旧库先补 [phase5e1.sql](../mall/src/main/resources/db/phase5e1.sql)，不重新导入基础表。Windows 演示脚本会自动执行增量迁移。默认使用本地数据库任务，不要求安装 RabbitMQ。登录超级管理员，打开 **系统日志 → 通知投递**。秒杀成单（E2）、发货、审核退款或定向发券后，刷新查看任务。历史通知不补发，系统公告仍直接发布。

「已送达」表示站内信已写入，不等于买家已读。页面只显示任务编号、业务分类、状态、时间、尝试次数和错误分类，不展示买家、运单号或通知正文。定位故障后，可对「已暂停」任务重新投递。只会尝试通知，不会重新发货、退款或发券。每次人工操作都写入操作日志。

## 如何启用 RabbitMQ

- **Windows**：先启动独立的本机 RabbitMQ，再运行 `python -X utf8 -u deploy/demo.py --rabbit`。该选项只连接回环地址，使用 Spring 本机默认连接设置，队列 `mall.notification.demo`。端口默认为 5672，可用 `MALL_DEMO_RABBIT_PORT` 指定其他端口。本机开发设置不用于公网。
- **Docker Compose**：按启动手册准备 `.env` 并另设非空的独立随机 `RABBITMQ_PASSWORD`，然后执行下列命令。附加文件提供单节点持久卷、独立用户和虚拟主机，不发布 AMQP 或管理端口。不要只改已有数据卷的初始化密码来轮换凭证。API 不等待队列健康才启动；队列短暂不可用时仍可提交业务事务。

```powershell
docker compose -f compose.yaml -f compose.rabbit.yaml up -d --build
```

- **独立 API**：设置 `MALL_DELIVERY_RABBIT=true` 和 Spring 的 `SPRING_RABBITMQ_HOST`、`SPRING_RABBITMQ_PORT`、`SPRING_RABBITMQ_USERNAME`、`SPRING_RABBITMQ_PASSWORD`、`SPRING_RABBITMQ_VIRTUAL_HOST`。队列名用 `MALL_DELIVERY_QUEUE` 指定，默认 `mall.notification.v1`。同一环境的实例使用相同模式、虚拟主机和队列，不同环境分开。模式切换先停旧实例，确认没有待消费消息再切换。

## 为什么分开记录发送与消费

1. **本地事务**：订单、审核或发券服务在原事务内调用 `OrderMessages`。任务表为发货按订单号、退款按申请 ID、定向发券按活动和用户建立唯一业务键。回滚不产生可见任务。退款驳回后再次申请属于新业务事件。
2. **领取**：默认每秒查一次，每批最多 32 条。条件更新领取 30 秒租约，写入随机租约号。线程或进程中断后可重新领取。发布期间不持有数据库行锁。投递线程池与订单定时任务共用两个调度线程。
3. **发送**：本地通道直接调用消费服务。RabbitMQ 通道发送持久化事件 UUID，不携带业务正文。使用持久队列、mandatory 退回检测和关联发布确认。确认等待上限 4 秒。确认成功只进入 `SENT`，60 秒内未看到消费完成则重新投递。旧回调必须匹配当前租约，不能把已完成任务改回待消费。
4. **消费**：`DeliveryService.consume` 用 `SELECT ... FOR UPDATE` 锁定事件。已完成直接返回，否则插入站内信、标记 `DONE`、清除任务正文并提交，监听器成功返回后由容器确认。失败回滚，避免在队列内无限立即重投，由数据库任务负责补偿。重复消费、迟到回执、人工重试都不应重复产生站内信。
5. **恢复**：发布失败或本地写入异常按 5、10、20、40、80 秒退避，每轮最多尝试 6 次。耗尽转为 `DEAD`，停止自动投递，已在途的有效消息仍可完成消费。管理员按任务编号和当前重试轮次条件更新，防止同一页面重复提交。这里使用数据库暂停区，不依赖 RabbitMQ 死信队列。

接口为 `GET /api/admin/deliveries?state=DEAD&pageNo=1` 和 `POST /api/admin/deliveries/{id}/retry?replays=0`。只对超级管理员开放。API 健康检查不代表通知通道健康；需要额外观察等待重试、已暂停数量和最早积压时间。当前不保证跨事件严格顺序，不是多节点高可用部署，已完成任务暂不自动清理。

## 可复现验证

常规完整回归使用本地通道。真实队列验收需要独立的本机测试 RabbitMQ（仅回环地址，端口 15683，默认本机开发连接，专用队列 `mall.notification.isolated`）和测试依赖 `pika`。不要指向演示或生产队列。测试在独立 MySQL 和 Redis 上运行，额外启动一个连接不可用的 API 进程，再用相同测试数据库启动正常进程。

```powershell
python -m pip install pika==1.3.2
python -X utf8 -u tests/verify.py --full --rabbit
```

覆盖原事务回滚、过期租约、丢失消费回执、并发人工重试、角色隔离、重启恢复和重复投递。连续发送八份同一 UUID 后再发送一个独立标记事件，待标记送达后检查两者总共只有两条站内信。
