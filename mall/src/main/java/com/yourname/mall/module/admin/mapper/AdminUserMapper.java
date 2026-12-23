package com.yourname.mall.module.admin.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.*;
import static com.yourname.mall.module.demo.mapper.DemoMapper.SAMPLES;

import java.util.List;
import java.util.Map;

@Mapper
public interface AdminUserMapper {
    @Select("""
        SELECT order_no AS orderNo,status,pay_amount AS payAmount,create_time AS createTime
        FROM orders WHERE deleted=0 AND user_id=#{id} AND user_id IN (SELECT id FROM `user` WHERE username<>'admin' AND id NOT IN (SELECT user_id FROM staff_role)) ORDER BY id DESC
        """)
    List<Map<String,Object>> orders(@Param("id") long id);

    @Update("""
        UPDATE `user` SET status=#{status} WHERE id=#{id} AND deleted=0 AND username<>'admin' AND id NOT IN (SELECT user_id FROM staff_role)
        """)
    int updateStatus(@Param("status") int status, @Param("id") long id);

    @Select("""
        <script>
        SELECT id, username, nickname, avatar, status, create_time AS createTime,
               IF(status=0,'正常','已禁用') AS statusName,
               COALESCE(r.points,0) AS points, COALESCE(r.growth,0) AS growth,
               (SELECT COUNT(*) FROM orders o WHERE o.user_id=u.id AND o.deleted=0) AS orderCount
        FROM `user` u LEFT JOIN reward_account r ON r.user_id=u.id
        WHERE deleted=0 AND username!='admin' AND NOT EXISTS (SELECT 1 FROM staff_role s WHERE s.user_id=u.id)
        <if test="buyer != null">AND (u.id=#{buyer} OR u.id IN """ + SAMPLES + """
        )</if>
        AND (username LIKE #{term} OR nickname LIKE #{term}) ORDER BY id DESC
        </script>
        """)
    Page<Map<String,Object>> buyers(Page<?> page, @Param("term") String term,@Param("buyer") Long buyer);
}
