SET NAMES utf8mb4;

-- 独立保存商家回复和可见性；隐藏不删除评价，也不释放订单明细的唯一约束。
CREATE TABLE IF NOT EXISTS review_management (
    review_id BIGINT PRIMARY KEY,
    hidden TINYINT NOT NULL DEFAULT 0,
    reply VARCHAR(500),
    replied_at DATETIME
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
