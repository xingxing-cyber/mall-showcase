package com.yourname.mall.module.knowledge.service;

import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.module.knowledge.vo.ChunkVO;
import com.yourname.mall.module.knowledge.vo.DocumentVO;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

public interface KnowledgeDocumentService {
    PageResult<DocumentVO> documents(long id, int pageNo);
    long upload(long id, MultipartFile file) throws IOException;
    PageResult<ChunkVO> chunks(long id, int pageNo);
    void toggle(long id, boolean enabled);
    void retry(long id);
    void resplit(long id);
    void deleteDocument(long id);
}
