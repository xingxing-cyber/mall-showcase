# E3 · 商品详情多级缓存

[项目首页](../README.md) · [启动与升级](setup.md) · [验证入口](development.md)

## 如何演示

从 E2 升级先执行 [phase5e3.sql](../mall/src/main/resources/db/phase5e3.sql)，为已有商品添加 `content_version`，不重建商品表。Windows 演示重启会自动迁移。首次打包需要 Maven 下载 Caffeine，后续可离线构建。

1. 以超级管理员进入[系统日志 → 商品缓存](http://localhost:5174/admin/#/logs?tab=cache)，记下本机的统计值。进入[商城](http://localhost:5173/products)，打开同一件在售商品两次，再回后台刷新。首次冷读需要加载资料，随后可命中 Caffeine。
2. 点击「清理本机缓存」并确认，重新打开该商品。若 Redis 副本仍在，二级命中会增加。此操作有审计记录，只清当前 API 实例的一级资料和空值缓存，不删 Redis，不清统计，不修改商品。
3. 在测试商品上先调整库存，重开详情即可看到新库存，资料仍可命中。再修改名称或规格价格，保存后重新访问会使用新资料版本。下架后访问原链接应提示已下架，而不是继续返回缓存的详情。

## 为什么不缓存整个响应

`GET /api/products/{spuId}` 既有富文本、图片和规格属性，又有经常变化的售价、销量、库存和上架状态。买家需要在支付、退款、普通下单、秒杀和补货后读到正确的交易数据。这里减少的是重复加载大字段和解析 JSON 的工作量，并不承诺命中缓存就完全不查数据库。

- [ProductSpuMapper.live](../mall/src/main/java/com/yourname/mall/module/product/mapper/ProductSpuMapper.java) 一次查询读取资料版本和交易字段，使用当前数据库快照。没有商品或已下架时，不读取旧资料。列表、购物车、下单、Agent 选品等不从这里获取交易依据。
- [ProductCache](../mall/src/main/java/com/yourname/mall/module/product/service/ProductCache.java) 以商品 ID 和版本组成键，Caffeine 的 `get` 合并同一实例、同一键的并发加载。资料写入后 45 秒过期，按序列化体积估算权重，预算 16 MiB，每项最低按 4 KiB 计。此预算不是 JVM 堆内存精确上限。
- [SharedProductCache](../mall/src/main/java/com/yourname/mall/module/product/service/SharedProductCache.java) 用 `mall:product:content:v1:{商品ID}:{资料版本}` 读写 Redis，随机有效期 300–420 秒。超过 256 KiB 的资料不写 Redis，在本机按超重项淘汰。缓存未命中时申请 4 秒租约，成功后再读一次；竞争者最多等待 5 轮，每轮休眠 20 毫秒，仍未命中则查库而不写共享副本。解锁用 Lua 核对持有人的令牌，锁只用于削减并发回源，不能代替业务事务。
- [ProductContentReader](../mall/src/main/java/com/yourname/mall/module/product/service/ProductContentReader.java) 只在资料回源时开启可重复读事务，确保商品与规格来自同一快照。事务中不等 Redis。返回前校验版本和规格 ID 顺序，按请求新建详情对象，合入实时数据。

## 一致性与故障边界

| 情况 | 实际行为 |
| --- | --- |
| 编辑与旧请求交错 | 后台保存商品或批量改上下架时，在更新事务中递增资料版本。新读只认新键；旧请求即使晚写也只能写旧键。旧副本自然过期。冷加载发现版本不符时整组重读一次；仍在变化则提示刷新。 |
| 空值穿透 | 非正 ID 直接拒绝。不存在的正 ID 在本机缓存 3 秒，最多 4096 个。新商品提交后清本机对应空值；其他实例可能仍有最多 3 秒的空值窗口。随机不同 ID 仍需限流。 |
| 热点与集中失效 | 本机合并资料加载；共享层短租约和随机过期时间降低热点重复加载与集中失效风险。数据库实时字段查询不合并。 |
| Redis 内容异常或不可用 | 反序列化失败、商品或规格信息不匹配时回源；Redis 访问异常后此实例绕过二级缓存 5 秒。MySQL 错误不会被当成空值。该降级仅针对商品资料，不代表依赖 Redis 的秒杀等功能也能离线运行。 |
| 部署维护 | 同一 Redis 数据库仅供同一商城环境使用。直接改库时须同步递增资料版本；从备份恢复或复用旧编号时应隔离旧缓存。上线前为共享缓存预留容量，避免挤占交易键。 |

## 后台指标口径

`GET /api/admin/product-cache` 返回当前进程累计数据，`DELETE /api/admin/product-cache/local` 只清本机缓存。默认仅超级管理员可用。一级命中率按 Caffeine 命中与未命中计算；二级命中率按 `Redis 命中 / (Redis 命中 + 资料回源)` 计算，包含降级回源。没有样本显示 `—`。实时字段查询、空值拦截独立计数。无效资料读数包括获锁后的再次检查，不等价于损坏的商品数量。多实例部署时这些数字不是集群总量。

## 隔离环境实测

运行 `python -X utf8 tests/verify.py --full --offline`（需已缓存构建依赖）。单实例下，24 个并发请求访问同一件冷缓存商品，静态资料只回源加载 1 次，实时字段查询 24 次。双实例下，A 修改商品后，仍持有旧一级缓存的 B 读到了新名称、规格和价格；B 下架后，A 返回已下架。这是功能回归结果，不是生产吞吐量测算。

[隔离回归](../tests/smoke.py)检查同商品并发读取、两级命中、更新回滚、库存实时性、旧版本隔离、下架与删除、空值、异常内容及锁竞争。[测试启动器](../tests/run.py)另起一个 JVM 检查两个实例共享 Redis、独立本地缓存，以及跨实例编辑和下架。最后只停止它自己启动的 Redis，检查冷读降级，重新启动后再验证共享命中。不要手动关闭演示库服务，也不要直接运行 HTTP 场景脚本。
