SET NAMES utf8mb4;

-- ============================================================
-- 仅限全新数据库！脚本含 DROP TABLE，禁止在已有数据的商城库上重跑。
-- 商城项目数据库建表脚本
-- MySQL 8.0 / utf8mb4
-- 对应《商城项目方案.md》第四节
-- ============================================================

CREATE DATABASE IF NOT EXISTS `mall`
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE `mall`;

-- ============================================================
-- 一、用户域
-- ============================================================

DROP TABLE IF EXISTS `user`;
CREATE TABLE `user` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `username`    VARCHAR(50)  NOT NULL COMMENT '用户名，唯一',
    `password`    VARCHAR(100) NOT NULL COMMENT 'BCrypt 加密后的密码',
    `nickname`    VARCHAR(50)  DEFAULT NULL COMMENT '昵称',
    `phone`       VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
    `avatar`      VARCHAR(255) DEFAULT NULL COMMENT '头像',
    `status`      TINYINT      NOT NULL DEFAULT 0 COMMENT '0正常 1禁用',
    `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除 0未删 1已删',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`),
    KEY `idx_phone` (`phone`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='用户表';

DROP TABLE IF EXISTS `user_address`;
CREATE TABLE `user_address` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT,
    `user_id`     BIGINT       NOT NULL COMMENT '用户id',
    `receiver`    VARCHAR(50)  NOT NULL COMMENT '收货人',
    `phone`       VARCHAR(20)  NOT NULL COMMENT '联系电话',
    `province`    VARCHAR(50)  NOT NULL COMMENT '省',
    `city`        VARCHAR(50)  NOT NULL COMMENT '市',
    `district`    VARCHAR(50)  NOT NULL COMMENT '区/县',
    `detail`      VARCHAR(255) NOT NULL COMMENT '详细地址',
    `is_default`  TINYINT      NOT NULL DEFAULT 0 COMMENT '是否默认 0否 1是',
    `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted`     TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='用户收货地址';

-- ============================================================
-- 二、商品域（SPU / SKU 两层）
-- ============================================================

DROP TABLE IF EXISTS `category`;
CREATE TABLE `category` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT,
    `parent_id`   BIGINT       NOT NULL DEFAULT 0 COMMENT '父id，0为一级分类',
    `name`        VARCHAR(50)  NOT NULL COMMENT '分类名',
    `level`       TINYINT      NOT NULL DEFAULT 1 COMMENT '层级 1/2',
    `sort`        INT          NOT NULL DEFAULT 0 COMMENT '排序，越小越前',
    `icon`        VARCHAR(255) DEFAULT NULL COMMENT '图标',
    `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted`     TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_parent_id` (`parent_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='商品分类';

DROP TABLE IF EXISTS `product_spu`;
CREATE TABLE `product_spu` (
    `id`          BIGINT        NOT NULL AUTO_INCREMENT,
    `category_id` BIGINT        NOT NULL COMMENT '所属分类',
    `name`        VARCHAR(200)  NOT NULL COMMENT '商品名',
    `subtitle`    VARCHAR(255)  DEFAULT NULL COMMENT '副标题/卖点',
    `main_image`  VARCHAR(255)  DEFAULT NULL COMMENT '主图',
    `images`      JSON          DEFAULT NULL COMMENT '轮播图数组',
    `detail`      LONGTEXT      DEFAULT NULL COMMENT '详情富文本',
    `price`       DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '展示价（最低 SKU 价，冗余）',
    `sales`       INT           NOT NULL DEFAULT 0 COMMENT '累计销量（冗余，用于排序展示）',
    `status`      TINYINT       NOT NULL DEFAULT 1 COMMENT '0下架 1上架',
    `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted`     TINYINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_category_id` (`category_id`),
    KEY `idx_status` (`status`),
    KEY `idx_price` (`price`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='商品SPU';

DROP TABLE IF EXISTS `product_sku`;
CREATE TABLE `product_sku` (
    `id`          BIGINT        NOT NULL AUTO_INCREMENT,
    `spu_id`      BIGINT        NOT NULL COMMENT '所属 SPU',
    `sku_name`    VARCHAR(200)  NOT NULL COMMENT '规格名，如 "红色 L"',
    `attrs`       JSON          DEFAULT NULL COMMENT '规格属性，如 {"颜色":"红","尺码":"L"}',
    `price`       DECIMAL(10,2) NOT NULL COMMENT '价格（真正卖价在这）',
    `stock`       INT           NOT NULL DEFAULT 0 COMMENT '库存（真正扣减在这）',
    `image`       VARCHAR(255)  DEFAULT NULL COMMENT '规格图',
    `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted`     TINYINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_spu_id` (`spu_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='商品SKU（价格与库存的载体）';

-- ============================================================
-- 三、交易域
-- ============================================================

DROP TABLE IF EXISTS `cart`;
CREATE TABLE `cart` (
    `id`          BIGINT   NOT NULL AUTO_INCREMENT,
    `user_id`     BIGINT   NOT NULL,
    `spu_id`      BIGINT   NOT NULL COMMENT '冗余，方便查商品信息',
    `sku_id`      BIGINT   NOT NULL,
    `quantity`    INT      NOT NULL DEFAULT 1 COMMENT '数量',
    `checked`     TINYINT  NOT NULL DEFAULT 1 COMMENT '是否勾选结算 0否 1是',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted`     TINYINT  NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    -- 同一用户同一 SKU 只有一条，加购时做数量累加
    UNIQUE KEY `uk_user_sku` (`user_id`, `sku_id`),
    KEY `idx_user_id` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='购物车';

DROP TABLE IF EXISTS `orders`;
CREATE TABLE `orders` (
    `id`            BIGINT        NOT NULL AUTO_INCREMENT,
    `order_no`      VARCHAR(32)   NOT NULL COMMENT '订单号（雪花算法）',
    `user_id`       BIGINT        NOT NULL,
    `total_amount`  DECIMAL(10,2) NOT NULL COMMENT '商品总额',
    `freight`       DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '运费',
    `pay_amount`    DECIMAL(10,2) NOT NULL COMMENT '应付金额 = 总额 + 运费',
    `status`        TINYINT       NOT NULL DEFAULT 0 COMMENT '0待支付 1待发货 2待收货 3已完成 4已取消 5已退款 6售后中',
    `receiver_info` JSON          NOT NULL COMMENT '收货信息快照（不关联地址表）',
    `remark`        VARCHAR(255)  DEFAULT NULL COMMENT '买家备注',
    `pay_time`      DATETIME      DEFAULT NULL,
    `ship_time`     DATETIME      DEFAULT NULL,
    `receive_time`  DATETIME      DEFAULT NULL,
    `close_time`    DATETIME      DEFAULT NULL COMMENT '关闭/取消时间',
    `create_time`   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time`   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted`       TINYINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_order_no` (`order_no`),
    KEY `idx_user_status` (`user_id`, `status`),
    KEY `idx_status_create` (`status`, `create_time`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='订单主表';

DROP TABLE IF EXISTS `order_item`;
CREATE TABLE `order_item` (
    `id`            BIGINT        NOT NULL AUTO_INCREMENT,
    `order_id`      BIGINT        NOT NULL,
    `order_no`      VARCHAR(32)   NOT NULL COMMENT '冗余，方便查询',
    `spu_id`        BIGINT        NOT NULL,
    `sku_id`        BIGINT        NOT NULL,
    -- ★ 快照字段：下单时复制一份，绝不关联商品表实时查
    `product_name`  VARCHAR(200)  NOT NULL COMMENT '商品名快照',
    `product_image` VARCHAR(255)  DEFAULT NULL COMMENT '商品图快照',
    `sku_name`      VARCHAR(200)  DEFAULT NULL COMMENT '规格名快照',
    `price`         DECIMAL(10,2) NOT NULL COMMENT '成交单价快照',
    `quantity`      INT           NOT NULL,
    `total_price`   DECIMAL(10,2) NOT NULL COMMENT '小计 = price * quantity',
    `create_time`   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_order_id` (`order_id`),
    KEY `idx_spu_id` (`spu_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='订单明细（含下单快照）';

-- ★ 库存占用流水：解决"超时取消后库存怎么还回去"以及重复取消的幂等
DROP TABLE IF EXISTS `stock_record`;
CREATE TABLE `stock_record` (
    `id`          BIGINT      NOT NULL AUTO_INCREMENT,
    `sku_id`      BIGINT      NOT NULL,
    `order_no`    VARCHAR(32) NOT NULL COMMENT '关联订单号',
    `quantity`    INT         NOT NULL COMMENT '占用数量',
    `status`      TINYINT     NOT NULL DEFAULT 0 COMMENT '0占用中 1已消耗 2已释放',
    `create_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    -- ★ 同一订单同一 SKU 只能有一条占用记录，天然防止重复回滚
    UNIQUE KEY `uk_order_sku` (`order_no`, `sku_id`),
    KEY `idx_sku_id` (`sku_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='库存占用流水';

DROP TABLE IF EXISTS `payment`;
CREATE TABLE `payment` (
    `id`            BIGINT        NOT NULL AUTO_INCREMENT,
    `order_id`      BIGINT        NOT NULL,
    `order_no`      VARCHAR(32)   NOT NULL,
    `pay_no`        VARCHAR(64)   NOT NULL COMMENT '支付流水号',
    `amount`        DECIMAL(10,2) NOT NULL,
    `pay_type`      TINYINT       NOT NULL DEFAULT 1 COMMENT '1模拟支付',
    `status`        TINYINT       NOT NULL DEFAULT 0 COMMENT '0待支付 1成功 2失败 3已退款',
    `callback_time` DATETIME      DEFAULT NULL COMMENT '回调时间',
    `create_time`   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time`   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    -- ★ 幂等保证：同一 pay_no 只能有一条
    UNIQUE KEY `uk_pay_no` (`pay_no`),
    KEY `idx_order_no` (`order_no`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='支付记录';

DROP TABLE IF EXISTS `review`;
CREATE TABLE `review` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT,
    `user_id`       BIGINT       NOT NULL,
    `order_id`      BIGINT       NOT NULL,
    `order_item_id` BIGINT       NOT NULL,
    `spu_id`        BIGINT       NOT NULL,
    `sku_id`        BIGINT       NOT NULL,
    `rating`        TINYINT      NOT NULL COMMENT '1-5 星',
    `content`       VARCHAR(500) DEFAULT NULL,
    `images`        JSON         DEFAULT NULL,
    `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `deleted`       TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    -- ★ 同一订单明细只能评价一次
    UNIQUE KEY `uk_order_item` (`order_item_id`),
    KEY `idx_spu_id` (`spu_id`),
    KEY `idx_user_id` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='商品评价';

-- ============================================================
-- 四、AI 域（Chat History：完整存档，与 ChatMemory 职责不同）
-- ============================================================

DROP TABLE IF EXISTS `ai_chat_session`;
CREATE TABLE `ai_chat_session` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT,
    `user_id`     BIGINT       NOT NULL,
    `session_key` VARCHAR(64)  NOT NULL COMMENT '会话标识，同时用作 ChatMemory 的 conversationId',
    `title`       VARCHAR(100) DEFAULT NULL COMMENT '会话标题（取首条消息前20字）',
    `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted`     TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_session_key` (`session_key`),
    KEY `idx_user_id` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='AI 会话表';

DROP TABLE IF EXISTS `ai_chat_message`;
CREATE TABLE `ai_chat_message` (
    `id`         BIGINT      NOT NULL AUTO_INCREMENT,
    `session_id` BIGINT      NOT NULL,
    `role`       VARCHAR(20) NOT NULL COMMENT 'user / assistant / order_user / order_assistant / system',
    `content`    TEXT        NOT NULL,
    `token_count` INT        NOT NULL DEFAULT 0 COMMENT '消耗 token，用于成本核算',
    `create_time` DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_session_id` (`session_id`, `create_time`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='AI 消息表（完整历史）';

-- 按 session_id 读取最近 20 条历史作为上下文，不需要额外的框架记忆表。

-- ============================================================
-- 五、初始化数据
-- ============================================================

-- 管理员由应用首次启动时从 MALL_ADMIN_PASSWORD 初始化，不预置密码。

-- 商品分类
INSERT INTO `category` (`id`, `parent_id`, `name`, `level`, `sort`) VALUES
(1, 0, '数码电器', 1, 1),
(2, 0, '服饰鞋包', 1, 2),
(3, 0, '食品生鲜', 1, 3),
(11, 1, '手机', 2, 1),
(12, 1, '笔记本电脑', 2, 2),
(13, 1, '耳机音响', 2, 3),
(21, 2, '男装', 2, 1),
(22, 2, '女装', 2, 2),
(31, 3, '零食', 2, 1);

-- 示例商品
INSERT INTO `product_spu` (`id`, `category_id`, `name`, `subtitle`, `main_image`, `price`, `sales`, `status`) VALUES
(1, 11, '智能手机 Pro', '骁龙旗舰芯片 2K 屏', '/upload/spu/phone.jpg', 3999.00, 128, 1),
(2, 13, '无线降噪耳机', '40dB 深度降噪 续航 30 小时', '/upload/spu/earphone.jpg', 499.00, 356, 1),
(3, 12, '轻薄笔记本电脑', '16G 内存 512G 固态', '/upload/spu/laptop.jpg', 5999.00, 76, 1);

INSERT INTO `product_sku` (`spu_id`, `sku_name`, `attrs`, `price`, `stock`, `image`) VALUES
(1, '黑色 8+256G', '{"颜色":"黑色","内存":"8+256G"}', 3999.00, 100, '/upload/sku/p1-black.jpg'),
(1, '白色 12+512G', '{"颜色":"白色","内存":"12+512G"}', 4999.00, 50, '/upload/sku/p1-white.jpg'),
(2, '曜石黑', '{"颜色":"曜石黑"}', 499.00, 200, '/upload/sku/e1-black.jpg'),
(2, '珍珠白', '{"颜色":"珍珠白"}', 499.00, 150, '/upload/sku/e1-white.jpg'),
(3, '银灰色', '{"颜色":"银灰色"}', 5999.00, 30, '/upload/sku/l1-gray.jpg'),
(3, '深空灰', '{"颜色":"深空灰"}', 6499.00, 20, '/upload/sku/l1-dark.jpg');
