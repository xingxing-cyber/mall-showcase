package com.yourname.mall.module.user.mapper;

import org.apache.ibatis.annotations.*;

@Mapper
public interface AccountVersionMapper {
    @Select("SELECT COALESCE(MAX(version),0) FROM account_version WHERE user_id=#{userId}")
    Long version(@Param("userId") long userId);

    @Select("""
        SELECT COUNT(*) FROM `user` u LEFT JOIN account_version v ON v.user_id=u.id
        WHERE u.id=#{userId} AND u.status=0 AND u.deleted=0 AND COALESCE(v.version,0)=#{version}
        """)
    Integer active(@Param("userId") long userId, @Param("version") long version);

    @Select("""
        SELECT COUNT(*) FROM demo_guest g JOIN `user` u ON u.id=g.user_id
        WHERE g.user_id>0 AND g.user_id=#{id} AND g.expires_at>NOW() AND u.username=#{name} AND u.status=0 AND u.deleted=0
        """)
    int activeGuest(@Param("id") long id, @Param("name") String name);

    @Insert("""
        INSERT INTO account_version(user_id,version) VALUES (#{userId},1) ON DUPLICATE KEY UPDATE version=version+1
        """)
    int invalidate(@Param("userId") long userId);
}
