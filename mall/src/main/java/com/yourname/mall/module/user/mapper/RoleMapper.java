package com.yourname.mall.module.user.mapper;

import org.apache.ibatis.annotations.*;

@Mapper
public interface RoleMapper {
    @Select("SELECT CASE WHEN EXISTS(SELECT 1 FROM demo_guest WHERE user_id=#{userId}) THEN 'GUEST' "
            + "ELSE COALESCE(MAX(role_code),'USER') END FROM staff_role WHERE user_id=#{userId}")
    String role(@Param("userId") long userId);
}
