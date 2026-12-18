package com.yourname.mall.module.admin.mapper;

import com.yourname.mall.module.admin.dto.Settings;

import org.apache.ibatis.annotations.*;

import java.math.BigDecimal;

@Mapper
public interface StoreSettingsMapper {
    @Insert("""
        INSERT INTO shop_settings(id,name,logo,freight,timeout_seconds) VALUES(1,#{name},#{logo},#{freight},#{timeout})
        ON DUPLICATE KEY UPDATE name=#{name},logo=#{logo},freight=#{freight},timeout_seconds=#{timeout}
        """)
    int save(@Param("name") String name, @Param("logo") String logo, @Param("freight") BigDecimal freight,
            @Param("timeout") long timeout);

    @Select("SELECT name,logo,freight,timeout_seconds FROM shop_settings WHERE id=1")
    Settings current();
}
