package com.yourname.mall.module.knowledge.service;

import com.yourname.mall.module.knowledge.dto.IndexBuildDTO;
import com.yourname.mall.module.knowledge.dto.KnowledgeSearchDTO;
import com.yourname.mall.module.knowledge.vo.IndexStatusVO;
import com.yourname.mall.module.knowledge.vo.SearchHitVO;
import java.util.List;

public interface KnowledgeIndexService {
    IndexStatusVO status(long baseId);
    void build(long baseId, IndexBuildDTO input);
    List<List<SearchHitVO>> retrieve(long baseId, KnowledgeSearchDTO input, List<String> localQueries);
    record Passage(long documentId, int seq, String filename, String content) {}
    List<Passage> localPassages(long baseId);
    List<SearchHitVO> search(long baseId, KnowledgeSearchDTO input);
}
