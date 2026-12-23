SET NAMES utf8mb4;

-- 只给商品静态资料分配版本；库存和销量变化不轮换缓存键。
SET @content_ddl = IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE()
    AND table_name='product_spu' AND column_name='content_version'), 'DO 0',
    'ALTER TABLE product_spu ADD COLUMN content_version BIGINT NOT NULL DEFAULT 1');
PREPARE content_stmt FROM @content_ddl;
EXECUTE content_stmt;
DEALLOCATE PREPARE content_stmt;
