package com.yourname.mall.module.message.service;

import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.module.message.dto.NoticeDTO;

import java.util.Map;

public interface MessageService {
    Long unread();
    PageResult<Map<String,Object>> list(boolean unreadOnly, int pageNo);
    void read(Long id);
    PageResult<Map<String,Object>> announcements(int pageNo);
    Long publish(NoticeDTO notice);
    void withdraw(long id);
}
