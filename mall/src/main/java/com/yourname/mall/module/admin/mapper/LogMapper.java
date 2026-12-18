package com.yourname.mall.module.admin.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.*;

import java.util.Map;

@Mapper
public interface LogMapper {
    @Select("""
        SELECT id,actor,actor_id AS actorId,module,action,target,created FROM operation_log
        WHERE (#{module}='' OR module=#{module}) AND (actor LIKE #{term} OR action LIKE #{term} OR target LIKE #{term}) ORDER BY id DESC
        """)
    Page<Map<String,Object>> search(Page<?> page, @Param("module") String module, @Param("term") String term);
}
