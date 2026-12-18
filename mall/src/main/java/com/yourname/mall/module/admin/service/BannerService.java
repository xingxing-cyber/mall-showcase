package com.yourname.mall.module.admin.service;

import com.yourname.mall.module.admin.dto.BannerDTO;

import java.util.List;
import java.util.Map;

public interface BannerService {
    List<Map<String,Object>> list();
    Long create(BannerDTO b);
    void edit(long id, BannerDTO b);
    void delete(long id);
}
