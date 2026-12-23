package com.yourname.mall.module.agent.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import java.util.List;

@Mapper
public interface QualityMapper {
    record Guide(long id,String name,int published) {}

    @Select("""
        SELECT a.id,JSON_UNQUOTE(JSON_EXTRACT(v.config,'$.name')) AS name,a.published
        FROM ai_agent a JOIN ai_agent_version v ON v.agent_id=a.id AND v.version=a.published
        WHERE a.deleted=0 ORDER BY a.updated DESC,a.id DESC
        """)
    List<Guide> guides();

    // 每个版本独立限量，多取一条判断是否截断。复核不参与调用统计，决策只归属原试算。
    @Select(ExecutionMapper.QUERY+"""
        WHERE t.agent_id=#{agent} AND t.version=#{version}
          AND m.create_time >= #{since} AND m.create_time <= #{until}
          AND JSON_UNQUOTE(JSON_EXTRACT(t.summary,'$.reason')) <> 'CART_REVIEW'
        ORDER BY t.message_id DESC LIMIT #{limit}
        """)
    List<ExecutionMapper.Row> sample(long agent,int version,java.time.LocalDateTime since,
                                     java.time.LocalDateTime until,long now,int limit);
}
