package com.yourname.mall.module.media.mapper;

import org.apache.ibatis.annotations.*;

@Mapper
public interface ImageOwnershipMapper {
    @Select("SELECT COUNT(*) FROM shop_image WHERE id=#{id} AND user_id=#{userId}")
    Integer owned(@Param("id") String id, @Param("userId") long userId);
}
