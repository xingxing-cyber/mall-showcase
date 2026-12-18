package com.yourname.mall.module.admin.mapper;

import org.apache.ibatis.annotations.*;

@Mapper
public interface OperationLogMapper {
    @Insert("""
        INSERT INTO operation_log(actor_id,actor,module,action,target)
        SELECT id,username,#{module},#{action},#{target} FROM `user` WHERE id=#{actorId}
        """)
    int record(@Param("module") String module, @Param("action") String action, @Param("target") String target,
            @Param("actorId") long actorId);
}
