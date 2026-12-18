package com.yourname.mall.module.admin.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

@Mapper
public interface StaffMapper {
    @Insert("INSERT INTO staff_role(user_id,role_code) VALUES(#{userId},#{role})")
    int assign(@Param("userId") long userId, @Param("role") String role);

    @Select("""
        SELECT u.id FROM `user` u JOIN staff_role s ON s.user_id=u.id
        WHERE u.id=#{id} AND u.deleted=0 AND u.username<>'admin' FOR UPDATE
        """)
    List<Long> lockStaff(@Param("id") long id);

    @Update("UPDATE staff_role SET role_code=#{role} WHERE user_id=#{id}")
    int changeRole(@Param("role") String role, @Param("id") long id);

    @Update("UPDATE `user` SET status=#{status} WHERE id=#{id}")
    int setStatus(@Param("status") int status, @Param("id") long id);

    @Select("""
        SELECT u.id,u.username,u.nickname,u.avatar,u.status,u.create_time AS created,COALESCE(s.role_code,'ADMIN') AS role
        FROM `user` u LEFT JOIN staff_role s ON s.user_id=u.id
        WHERE u.deleted=0 AND (s.user_id IS NOT NULL OR u.username='admin') AND (u.username LIKE #{term} OR u.nickname LIKE #{term})
        ORDER BY (u.username='admin') DESC,u.id DESC
        """)
    Page<Map<String,Object>> listStaff(Page<?> page, @Param("term") String term);

    @Select("""
        SELECT id,username,success,device,created FROM login_event WHERE username LIKE #{term}
        AND (#{success} IS NULL OR success=#{success}) ORDER BY id DESC
        """)
    Page<Map<String,Object>> events(Page<?> page, @Param("term") String term, @Param("success") Integer success);
}
