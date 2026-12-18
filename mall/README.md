# 商城项目（mall）

个人作品集级单体商城系统，含 AI 智能客服。
对应设计文档：[商城项目方案.md](../商城项目方案.md)

## 技术栈（版本均已实测验证）

| 组件 | 版本 |
|---|---|
| JDK | 17.0.9 |
| Spring Boot | 3.5.6 |
| Spring AI | 1.1.8 |
| MyBatis-Plus | 3.5.9（需额外引入 `mybatis-plus-jsqlparser`，见「踩过的坑」） |
| MySQL | 8.0.34 |
| Redis | 7.x |
| Knife4j | 4.5.0 |
| JWT | jjwt 0.12.6 |

---

## 当前进度

### ✅ 已完成并通过实测

| 模块 | 接口 | 状态 |
|---|---|---|
| **认证** | `POST /api/auth/register`、`POST /api/auth/login` | ✅ |
| **用户** | `GET /api/user/info` | ✅ |
| **分类** | `GET /api/categories` | ✅ |
| **商品** | `GET /api/products`（分页/分类/关键词/排序）、`GET /api/products/{id}` | ✅ |
| **购物车** | `POST/GET /api/cart`、`PUT /api/cart/{id}`、`DELETE /api/cart/{id}` | ✅ |
| **订单** | `POST /api/orders`、`GET /api/orders`、`PUT /api/orders/{no}/cancel`、`PUT /api/orders/{no}/receive` | ✅ |
| **支付** | `POST /api/pay/create`、`POST /api/pay/callback`、`GET /api/pay/status/{no}` | ✅ |
| **后台** | `GET /api/admin/orders`、`PUT /api/admin/orders/{no}/ship` | ✅ |

### 交易补全、管理与客服

| 模块 | 接口 |
|---|---|
| 收货地址 | `GET/POST /api/addresses`，`DELETE /api/addresses/{id}` |
| 买家评价 | `POST /api/reviews`，`GET /api/products/{spuId}/reviews?pageNo=1` |
| 分类 | `GET /api/categories`，`POST /api/admin/categories`，`PUT/DELETE /api/admin/categories/{id}` |
| 商品 | `GET/POST /api/admin/products`，`GET/PUT/DELETE /api/admin/products/{id}` |
| 订单明细 | `GET /api/admin/orders/{id}/items`（发货接口仍使用订单号） |
| 统计 | `GET /api/admin/statistics` |
| 会话 | `GET /api/ai/sessions`，`GET /api/ai/sessions/{key}/messages` |
| 问答 | `POST /api/ai/chat`，`POST /api/ai/chat/stream` |

编辑商品提交完整的 `skus` 列表，保留的规格需提供 `id` 和读取时的 `originalStock`，未提交的原有规格会被移除。后台只允许管理员访问。

## 快速启动

参见[根目录说明](../README.md)。不再预置管理员密码，首次启动通过环境变量 `MALL_ADMIN_PASSWORD` 初始化。已有数据库不要重新执行建表脚本。

## 已验证的关键设计

### ★ 1. 订单状态机（`OrderStatus`）

合法流转集中声明在静态表里，service 只调 `canTransitTo()`：

```
待支付(0) → 待发货(1) / 已取消(4)
待发货(1) → 待收货(2) / 已退款(5)
待收货(2) → 已完成(3) / 已退款(5)
已完成(3) → 售后中(6)
```

实测：重复取消被拦截（`code=5003`），不会重复处理。

### ★ 2. 防超卖

```sql
UPDATE product_sku SET stock = stock - #{qty}
WHERE id = #{skuId} AND stock >= #{qty}
```

靠数据库行锁保证原子性，影响行数为 0 即库存不足，抛异常触发事务回滚。

### ★ 3. 库存占用流水（`stock_record`）

解决「超时取消后库存怎么还回去」+「重复取消不能重复加库存」：

- 下单：状态 `0 占用中`
- 支付成功：`1 已消耗`
- 取消/超时：`2 已释放`

释放时**先改状态（带 `WHERE status=0` 条件）再回滚库存**，保证幂等。
实测：取消后 98→100，重复取消仍是 100。

### ★ 4. 下单幂等

`idempotentToken` + Redis `SETNX`，10 分钟有效。
实测：第二次提交返回 `code=1006 请勿重复提交`，库存只扣一次。

### ★ 5. 事务边界

订单 + 明细 + 扣库存 + 流水 → 同一个 `@Transactional`。
实测：一个 SKU 库存不足时，**已扣的另一个 SKU 库存正确回滚**，订单表无新增。

### ★ 6. 订单快照

- `order_item` 的 `productName/productImage/skuName/price` 全部是下单时复制的
- `orders.receiverInfo` 存地址 JSON 快照

商家改名、改价、下架、用户删地址，历史订单都不受影响。

### ★ 7. 越权防护

所有按 id 的操作都校验归属：

- 购物车：`requireOwn(userId, cartId)`
- 订单：`getByOrderNo` 校验 `userId`
- 地址：下单时校验 `address.userId`

### ★ 8. 支付安全（验签 + 幂等 + 主动查询）

方案 §7.4 要求的三件事全部落实：

| 措施 | 实现 | 实测结果 |
|---|---|---|
| **验签** | `sign = MD5(secret + payNo + orderNo + amount)` | 伪造签名返回 `6002 签名校验失败`，订单状态不变 |
| **幂等** | `payment.uk_pay_no` + `status=待支付` 条件更新 | 重复回调 3 次，状态/库存/记录数完全不变 |
| **金额校验** | 比对 `payment.amount` 与回调 `amount` | 防篡改 |
| **状态机** | `transitStatus(WHERE status=待支付)` | 并发回调只有一个生效 |
| **主动查询** | 处理完重新查订单状态并告警 | 防回调丢失 |

**支付成功后库存流水变为「已消耗」**（`status 0→1`），此后取消订单不会再释放这部分库存，避免「付了钱还退货回库存」导致的超卖。

### ★ 9. 完整订单生命周期

```
待支付(0) ──支付回调──▶ 待发货(1) ──后台发货──▶ 待收货(2) ──确认收货──▶ 已完成(3)
    │
    └──取消/超时──▶ 已取消(4)
```

实测全链路：
```
下单 3999 → 支付 → 状态 1 → 发货 → 状态 2 → 收货 → 状态 3
                pay_time ✅  ship_time ✅  receive_time ✅
```

**已支付订单不能取消**（返回 `5003 当前状态【待发货】不可取消`），防止资损。

### ★ 10. 订单超时自动取消

方案 §7.2 定版方案：**Redis ZSet + 定时轮询**。

| 配置 | dev | prod |
|---|---|---|
| 超时时长 | 120 秒（便于演示） | 1800 秒 |
| 扫描间隔 | 20 秒 | 60 秒 |

配置在 `application-{profile}.yml` 的 `mall.order.*`，可通过环境变量覆盖。

**三层保障**：

| 层 | 作用 | 实测 |
|---|---|---|
| **Redis ZSet** | 主路径，按到期时间精确取 | 30 秒后自动取消 ✅ |
| **分布式锁** | 多实例部署时只有一个在扫 | `SETNX mall:order:timeout:lock` |
| **数据库兜底** | Redis 重启丢数据时仍能取消 | 手工改创建时间后成功取消 ✅ |

**幂等的三道保险**：
1. `transitStatus(WHERE status=待支付)` —— 并发下只有一个生效
2. 库存流水 `WHERE status=占用中` —— 只释放一次
3. 已支付订单流水是「已消耗」，超时任务碰不到

**实测验证**：

```
下单 → 库存 200→198
等 30 秒 → 订单状态 0→4（已取消），库存 198→200，流水 0→2（已释放）
```

```
下单 → 立即支付 → 状态=待发货，库存 149
等 50 秒（超时已过） → 状态仍是 1，库存仍是 149，流水仍是 1（已消耗）
```

**前端配合**：待支付订单显示倒计时，归零时提示并自动刷新；页面每 30 秒静默轮询，后端取消了订单前端能自己变过来。

---

## ⚠️ 踩过的坑（都已在代码里规避）

### 坑 1：MyBatis-Plus 3.5.9 分页插件不在 starter 里

`PaginationInnerInterceptor` 已拆到独立模块，不加会报「找不到符号」：

```xml
<dependency>
    <groupId>com.baomidou</groupId>
    <artifactId>mybatis-plus-jsqlparser</artifactId>
    <version>${mybatis-plus.version}</version>
</dependency>
```

### 坑 2：`Result.isSuccess()` 会多序列化一个字段

Lombok 的 `isSuccess()` 被 Jackson 识别为属性，响应里会多出 `"success": true`。
加 `@JsonIgnore` 解决。

### AI 配置与会话

未配置服务时使用禁用标记，进入模型调用前直接返回业务提示。不再初始化额外的框架记忆表，`ai_chat_message` 保留完整问答，按会话倒序取 20 条再恢复为时间顺序作为上下文。

### 坑 5：Windows + PowerShell 改 Java 源码会写进 BOM

`Set-Content -Encoding UTF8` 在 PowerShell 5.1 下写入 BOM，javac 报 `非法字符: '\ufeff'`。
改源码请用 IDE 或 `[System.IO.File]::WriteAllText(..., UTF8Encoding($false))`。

### 坑 6：PowerShell 不支持 `<` 重定向

`mysql ... < schema.sql` 会报 `RedirectionNotSupported`，要用管道：
```powershell
Get-Content schema.sql -Raw | mysql -u root -p
```

---

## 数据库表

| 表 | 说明 |
|---|---|
| `user` / `user_address` | 用户与地址 |
| `category` / `product_spu` / `product_sku` | SPU/SKU 两层商品模型 |
| `cart` | 购物车（`uk_user_sku` 保证同款只一条） |
| `orders` / `order_item` | 订单主表 + 明细（含快照） |
| `stock_record` | ★ 库存占用流水 |
| `payment` | 支付记录（`uk_pay_no` 保证回调幂等） |
| `review` | 评价（`uk_order_item` 保证一条订单明细只能评价一次） |
| `ai_chat_session` / `ai_chat_message` | AI 完整对话历史 |
