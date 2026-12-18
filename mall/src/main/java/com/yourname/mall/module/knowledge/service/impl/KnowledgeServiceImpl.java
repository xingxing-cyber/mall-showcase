package com.yourname.mall.module.knowledge.service.impl;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.admin.service.OperationLog;
import com.yourname.mall.module.knowledge.dto.KnowledgeBaseDTO;
import com.yourname.mall.module.knowledge.entity.KnowledgeBase;
import com.yourname.mall.module.knowledge.mapper.KnowledgeBaseMapper;
import com.yourname.mall.module.knowledge.service.KnowledgeService;
import com.yourname.mall.module.knowledge.vo.KnowledgeBaseVO;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class KnowledgeServiceImpl implements KnowledgeService {
    private final KnowledgeBaseMapper bases;
    private final OperationLog log;

    @Override
    public List<KnowledgeBaseVO> list() {
        return bases.summaries();
    }

    @Override
    @Transactional
    public long save(Long id, KnowledgeBaseDTO input) {
        KnowledgeBase base = new KnowledgeBase();
        base.setId(id);
        base.setName(input.name().strip());
        base.setDescription(input.description()==null ? "" : input.description().strip());
        base.setEnabled(input.enabled() ? 1 : 0);
        try {
            if (id==null) bases.insert(base);
            else if (bases.updateById(base)==0) throw missing();
        } catch (DuplicateKeyException e) {
            throw BusinessException.of(ResultCode.PARAM_ERROR,"已有同名知识库，请更换名称");
        }
        log.record("AI 管理",id==null ? "新建知识库" : "编辑知识库","知识库 #"+base.getId());
        return base.getId();
    }

    @Override
    @Transactional
    public void deleteBase(long id) {
        if (bases.deleteById(id)==0) throw missing();
        log.record("AI 管理","删除知识库","知识库 #"+id);
    }

    private static BusinessException missing() {
        return BusinessException.of(ResultCode.NOT_FOUND,"知识库或文档不存在，或尚未处理完成");
    }
}
