package com.yourname.mall.module.user.mapper;

import org.apache.ibatis.annotations.*;

@Mapper
public interface DefaultAddressMapper {
    @Select("SELECT id FROM `user` WHERE id=#{userId} FOR UPDATE")
    Long lockUser(@Param("userId") long userId);

    @Update("UPDATE user_address SET is_default=0 WHERE user_id=#{userId} AND deleted=0")
    int clearDefaults(@Param("userId") long userId);

    @Update("""
        UPDATE user_address SET is_default=1 WHERE user_id=#{userId} AND id=#{addressId} AND deleted=0
        """)
    int setDefault(@Param("userId") long userId, @Param("addressId") long addressId);
}
