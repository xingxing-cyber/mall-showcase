package com.yourname.mall.module.ai.mapper;

import com.yourname.mall.module.ai.entity.ModelConfig;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface ModelSettingsMapper extends BaseMapper<ModelConfig> {
    record Route(long primaryId, Long backupId) {}

    @Update("UPDATE ai_routing SET backup_id=NULL WHERE id=1 AND backup_id=#{id}")
    int clearBackup(@Param("id") long id);

    @Update("UPDATE ai_routing SET primary_id=#{primaryId},backup_id=#{backupId} WHERE id=1")
    int route(@Param("primaryId") long primaryId, @Param("backupId") Long backupId);

    @Update("UPDATE ai_routing SET primary_id=1, backup_id=NULL WHERE id=1")
    int defaultRoute();

    @Update("""
        UPDATE ai_settings SET enabled=0,endpoint='',model='',encrypted_key='',managed=0,label='客服模型',
        temperature=0.7,max_tokens=1024,timeout_seconds=60,input_rate=NULL,output_rate=NULL WHERE id=1
        """)
    int resetDefault();

    @Select("""
        <script>
        SELECT primary_id,backup_id FROM ai_routing WHERE id=1
        <if test="lock">FOR UPDATE</if>
        </script>
        """)
    Route routing(@Param("lock") boolean lock);

    @Select("SELECT * FROM ai_settings ORDER BY id")
    List<ModelConfig> catalog();
}
