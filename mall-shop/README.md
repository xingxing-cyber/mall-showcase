# 商城前台（mall-shop）

用户端 Vue 3 工程。对应设计文档 §2「前端」的商城前台部分。

## 技术栈

| 组件 | 版本 |
|---|---|
| Vue | 3.5 |
| Vite | 6.4 |
| Vue Router | 4.5 |
| Pinia | 2.3 |
| Element Plus | 2.9 |
| Axios | 1.7 |

## 启动

```bash
# 1. 先确保后端在跑（8080）
cd ../mall && java -jar target/mall-0.0.1-SNAPSHOT.jar

# 2. 装依赖（首次）
npm install --registry=https://registry.npmmirror.com

# 3. 启动开发服务器
npm run dev
```

访问 <http://localhost:5173>

> `/api` 已由 Vite 代理到 `http://127.0.0.1:8080`，开发期无跨域问题。

## 构建

```bash
npm run build     # 产物在 dist/
```

## 页面结构

| 路由 | 页面 | 说明 |
|---|---|---|
| `/` | 首页 | 分类导航 + 商品网格 |
| `/products` | 商品列表 | 分类筛选、关键词、排序、分页 |
| `/products/:spuId` | 商品详情 | 图片切换、SKU 选择、加购、立即购买 |
| `/cart` | 购物车 | 需登录。勾选、改数量、删除、结算 |
| `/orders` | 我的订单 | 需登录。按状态筛选、取消、确认收货 |
| `/orders/:orderNo` | 订单详情 | 收货信息、商品清单、金额 |
| `/login` | 登录/注册 | 同一页面 Tab 切换 |

## 目录结构

```
src/
├── api/index.js           所有接口定义，统一从这里调
├── utils/request.js       axios 封装（token 注入、错误提示、401 跳转）
├── router/index.js        路由 + 登录守卫
├── stores/
│   ├── user.js            登录态、用户信息
│   └── cart.js            购物车、角标数量
├── layouts/ShopLayout.vue 顶部导航 + 页脚
├── views/                 各页面
└── styles/main.css        全局样式、商品网格
```

## 关键实现

### 1. axios 统一封装

`utils/request.js` 做了三件事：

- 请求前自动从 localStorage 取 token 塞进 `Authorization`
- 响应里 `code !== 0` 统一弹错误提示
- `code=1002/2005` 或 HTTP 401 → 清 token 并跳登录页（带 `redirect` 参数，登录后回到原页面）

### 2. 登录守卫

`router.beforeEach` 检查 `meta.requiresAuth`，未登录跳 `/login?redirect=原路径`。

### 3. 购物车状态

`stores/cart.js` 维护 `items` 和 `totalCount`（导航栏角标）。
每次变更后重新 `load()`，保证角标与列表一致。

### 4. 详情页 SKU 选择

- 默认选中第一个**有货**的 SKU
- 无货的规格置灰不可点
- 数量上限跟随所选 SKU 的库存
- 切换 SKU 时若有规格图会自动切主图

## 收货地址、评价和客服

- 购物车结算和立即购买共用地址弹窗，可新增、选择和删除当前用户的地址。
- 已收货订单从详情页按商品评价；商品详情显示均分和分页评价列表。
- 右下角智能客服使用带 Authorization 的 fetch POST 读取 SSE，支持停止、历史记录和续聊。配置见[根目录说明](../README.md)。
- 旧示例图片路径由 `src/utils/productImage.js` 映射到本地矢量图。

## 已实现：支付倒计时

待支付订单在**订单列表**和**订单详情**都显示倒计时：

- 组件：`src/components/Countdown.vue`
- 数据来自后端 `remainSeconds`（避免客户端时钟不准）
- 剩余 60 秒内变红告警
- 归零时提示「支付超时，订单即将自动取消」，3 秒后刷新
- 订单页每 30 秒静默轮询，后端取消订单后前端自动同步

> dev 环境超时是 **2 分钟**（`application-dev.yml` 里 `mall.order.timeout-seconds: 120`），
> prod 是 30 分钟。演示时可以调小。

## 与后端的接口对照

| 前端调用 | 后端接口 |
|---|---|
| `login()` | `POST /api/auth/login` |
| `register()` | `POST /api/auth/register` |
| `getCategoryTree()` | `GET /api/categories` |
| `getProducts()` | `GET /api/products` |
| `getProductDetail()` | `GET /api/products/{spuId}` |
| `getCart()` / `addToCart()` | `GET` / `POST /api/cart` |
| `updateCartQuantity()` | `PUT /api/cart/{id}?quantity=` |
| `updateCartChecked()` | `PUT /api/cart/{id}/checked?checked=` |
| `removeCartItem()` | `DELETE /api/cart/{id}` |
| `createOrder()` | `POST /api/orders` |
| `getOrders()` | `GET /api/orders?status=` |
| `cancelOrder()` | `PUT /api/orders/{orderNo}/cancel` |
| `receiveOrder()` | `PUT /api/orders/{orderNo}/receive` |
