package com.yourname.mall.module.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yourname.mall.module.order.entity.Order;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface OrderMapper extends BaseMapper<Order> {

    /**
     * ★ 乐观状态流转：只有当前状态符合预期才更新。
     *
     * WHERE status = #{from} 是关键 ——
     * 两个线程同时取消同一订单时，只有一个能更新成功（返回 1），
     * 另一个返回 0，从而避免重复处理。
     */
    @Update("UPDATE orders SET status = #{to}, update_time = NOW() "
            + "WHERE id = #{id} AND status = #{from} AND deleted = 0")
    int transitStatus(@Param("id") Long id,
                      @Param("from") Integer from,
                      @Param("to") Integer to);
}
