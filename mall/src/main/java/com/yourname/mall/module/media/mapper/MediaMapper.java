package com.yourname.mall.module.media.mapper;

import com.yourname.mall.module.media.vo.ImageContent;

import org.apache.ibatis.annotations.*;

@Mapper
public interface MediaMapper {
    @Insert("INSERT INTO shop_image(id,user_id,mime,content) VALUES (#{id},#{owner},#{mime},#{content})")
    int store(@Param("id") String id, @Param("owner") long owner, @Param("mime") String mime,
            @Param("content") byte[] content);

    @Select("SELECT mime,content FROM shop_image WHERE id=#{id}")
    ImageContent find(@Param("id") String id);
}
