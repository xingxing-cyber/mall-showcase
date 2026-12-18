package com.yourname.mall.module.message.service.impl;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.admin.service.OperationLog;
import com.yourname.mall.module.message.dto.NoticeDTO;
import com.yourname.mall.module.message.mapper.MessageMapper;
import com.yourname.mall.module.message.service.MessageService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class MessageServiceImpl implements MessageService {
    private final MessageMapper mapper;
    private final OperationLog logs;

    @Override
    public Long unread() {
        long user = UserContext.requireUserId();
        return mapper.unread(user);
    }

    @Override
    @Transactional(readOnly=true)
    public PageResult<Map<String,Object>> list(boolean unreadOnly, int pageNo) {
        long user = UserContext.requireUserId();
        return PageResult.of(mapper.inbox(PageResult.request(pageNo),user,unreadOnly));
    }

    @Override
    public void read(Long id) {
        long user = UserContext.requireUserId();
        mapper.markRead(user, id);
    }

    @Override
    public PageResult<Map<String,Object>> announcements(int pageNo) {
        return PageResult.of(mapper.announcements(PageResult.request(pageNo)));
    }

    @Override
    @Transactional
    public Long publish(NoticeDTO notice) {
        mapper.publish(notice.title().strip(), notice.body().strip());
        Long id = mapper.lastId();
        logs.record("系统公告","发布公告","公告 #"+id);
        return id;
    }

    @Override
    @Transactional
    public void withdraw(long id) {
        if (mapper.withdraw(id)!=1)
            throw BusinessException.of(ResultCode.NOT_FOUND,"公告不存在或已经撤回");
        logs.record("系统公告","撤回公告","公告 #"+id);
    }
}
