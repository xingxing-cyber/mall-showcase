package com.yourname.mall.module.user.mapper;

import org.apache.ibatis.annotations.*;

@Mapper
public interface RoleMapper {
    @Select("SELECT COALESCE(MAX(role_code),'USER') FROM staff_role WHERE user_id=#{userId}")
    String role(@Param("userId") long userId);
}
