package com.yourname.mall.module.user.mapper;

import org.apache.ibatis.annotations.*;

@Mapper
public interface LoginEventMapper {
    @Insert("""
        INSERT INTO login_event(username,success,device) VALUES(LEFT(#{username},50),#{success},#{device})
        """)
    int record(@Param("username") String username, @Param("success") boolean success,
            @Param("device") String device);
}
