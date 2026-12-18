package com.yourname.mall.module.knowledge.service;

import com.yourname.mall.module.knowledge.dto.KnowledgeBaseDTO;
import com.yourname.mall.module.knowledge.vo.KnowledgeBaseVO;

import java.util.List;

public interface KnowledgeService {
    List<KnowledgeBaseVO> list();
    long save(Long id, KnowledgeBaseDTO input);
    void deleteBase(long id);
}
