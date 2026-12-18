package com.yourname.mall.module.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yourname.mall.module.order.entity.OrderItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import java.util.List;

@Mapper
public interface OrderItemMapper extends BaseMapper<OrderItem> {
    @Select("""
        <script>
        SELECT i.*, (r.id IS NOT NULL) AS reviewed FROM order_item i
        LEFT JOIN review r ON i.id=r.order_item_id
        WHERE i.order_id IN
        <foreach item="id" collection="ids" open="(" separator="," close=")">#{id}</foreach>
        ORDER BY i.id
        </script>
        """)
    List<OrderItem> withReviews(@Param("ids") List<Long> ids);
}
