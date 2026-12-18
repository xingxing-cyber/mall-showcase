package com.yourname.mall.module.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yourname.mall.module.product.entity.ProductSku;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ProductSkuMapper extends BaseMapper<ProductSku> {

    /**
     * ★ 扣减库存 —— 防超卖的核心。
     *
     * 用 stock >= qty 作为更新条件，靠数据库行锁保证原子性，
     * 避免了"先查后改"的竞态。返回 0 说明库存不足。
     */
    @Update("UPDATE product_sku SET stock = stock - #{qty} "
            + "WHERE id = #{skuId} AND stock >= #{qty} AND deleted = 0 AND price = #{price}")
    int deductStock(@Param("skuId") Long skuId, @Param("qty") Integer qty,
                    @Param("price") java.math.BigDecimal price);

    /** ★ 回滚库存：取消/超时释放时用，同样要存在性校验 */
    @Update("UPDATE product_sku SET stock = stock + #{qty} "
            + "WHERE id = #{skuId} AND deleted = 0")
    int restoreStock(@Param("skuId") Long skuId, @Param("qty") Integer qty);
}
