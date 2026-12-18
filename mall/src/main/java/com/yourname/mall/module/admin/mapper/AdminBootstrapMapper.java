package com.yourname.mall.module.admin.mapper;

import org.apache.ibatis.annotations.*;

@Mapper
public interface AdminBootstrapMapper {
    @Insert("""
        INSERT INTO `user`(username,password,nickname) VALUES ('admin',#{hash},'管理员')
        ON DUPLICATE KEY UPDATE password=IF(BINARY password=BINARY #{placeholder}, #{hash}, password)
        """)
    int initialize(@Param("hash") String hash, @Param("placeholder") String placeholder);
}
