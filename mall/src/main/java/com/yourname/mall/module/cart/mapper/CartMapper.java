package com.yourname.mall.module.cart.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yourname.mall.module.cart.entity.Cart;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CartMapper extends BaseMapper<Cart> {
    // 唯一键包含已删除的行，复用原行而不是重复插入。
    @Select("SELECT * FROM cart WHERE user_id=#{userId} AND sku_id=#{skuId} FOR UPDATE")
    Cart lockItem(Long userId, Long skuId);

    // 在锁定 SKU 后再读商品和分类，直到整个加购事务提交前都不允许下架或改名。
    @Select("""
        SELECT p.name FROM product_spu p JOIN category c ON c.id=p.category_id
        WHERE p.id=#{id} AND p.deleted=0 AND p.status=1 AND c.deleted=0 FOR SHARE
        """)
    String visibleName(long id);

    @Update("UPDATE cart SET deleted=0, checked=1, quantity=#{quantity} WHERE id=#{id}")
    void activate(Long id, int quantity);
}
