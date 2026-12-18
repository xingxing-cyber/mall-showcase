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

    @Update("UPDATE cart SET deleted=0, checked=1, quantity=#{quantity} WHERE id=#{id}")
    void activate(Long id, int quantity);
}
