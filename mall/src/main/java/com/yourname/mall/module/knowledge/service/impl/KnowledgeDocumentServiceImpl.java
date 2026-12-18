package com.yourname.mall.module.knowledge.service.impl;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.admin.service.OperationLog;
import com.yourname.mall.module.knowledge.entity.KnowledgeDocument;
import com.yourname.mall.module.knowledge.mapper.KnowledgeBaseMapper;
import com.yourname.mall.module.knowledge.mapper.KnowledgeChunkMapper;
import com.yourname.mall.module.knowledge.mapper.KnowledgeDocumentMapper;
import com.yourname.mall.module.knowledge.mapper.KnowledgeIndexMapper;
import com.yourname.mall.module.knowledge.service.KnowledgeDocumentService;
import com.yourname.mall.module.knowledge.vo.ChunkVO;
import com.yourname.mall.module.knowledge.vo.DocumentVO;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Service
@RequiredArgsConstructor
public class KnowledgeDocumentServiceImpl implements KnowledgeDocumentService {
    private final KnowledgeBaseMapper bases;
    private final KnowledgeDocumentMapper documents;
    private final KnowledgeChunkMapper chunks;
    private final KnowledgeIndexMapper indexes;
    private final OperationLog log;

    @Override
    @Transactional(readOnly=true)
    public PageResult<DocumentVO> documents(long id, int pageNo) {
        require(bases.selectById(id)!=null);
        return PageResult.of(documents.documents(PageResult.request(pageNo),id));
    }

    @Override
    @Transactional
    public long upload(long id, MultipartFile file) throws IOException {
        String name = file.getOriginalFilename();
        if (name==null || name.length()>180 || name.chars().anyMatch(Character::isISOControl)
                || !name.matches("(?i)[^/\\\\]+\\.(pdf|docx?|txt|md|markdown)")) {
            throw invalid("请选择 PDF、Word、TXT 或 Markdown 文件，文件名不超过 180 字");
        }
        if (file.isEmpty() || file.getSize()>3*1024*1024) throw invalid("文件不能为空，且不能超过 3 MB");
        var doc = new KnowledgeDocument();
        doc.setBaseId(id);
        doc.setFilename(name);
        doc.setFileSize((int) file.getSize());
        doc.setSource(file.getBytes());
        require(documents.enqueue(doc)>0);
        long document = doc.getId();
        log.record("AI 管理","上传知识文档","知识库 #"+id+" 文档 #"+document);
        return document;
    }

    @Override
    @Transactional(readOnly=true)
    public PageResult<ChunkVO> chunks(long id, int pageNo) {
        require(documents.ready(id)>0);
        return PageResult.of(chunks.chunks(PageResult.request(pageNo),id));
    }

    @Override
    @Transactional
    public void toggle(long id, boolean enabled) {
        require(documents.setEnabled(enabled,id)>0);
        log.record("AI 管理",enabled?"启用知识文档":"停用知识文档","文档 #"+id);
    }

    @Override
    @Transactional
    public void retry(long id) {
        if (documents.retry(id)==0) throw invalid("仅处理失败的文档可以重试");
        log.record("AI 管理","重新解析","文档 #"+id);
    }

    @Override
    @Transactional
    public void resplit(long id) {
        var doc = documents.selectById(id);
        require(doc!=null);
        long baseId = doc.getBaseId();
        require(indexes.lockBase(baseId)!=null);
        var job = indexes.lockCurrent(baseId);
        if (job!=null && job.busy()) throw invalid("索引正在构建，请完成后再重新切片");
        if (documents.resplit(id,baseId)==0) throw invalid("仅解析完成的文档可以重新切片");
        log.record("AI 管理","重新切片","文档 #"+id);
    }

    @Override
    @Transactional
    public void deleteDocument(long id) {
        require(documents.deleteById(id)>0);
        log.record("AI 管理","删除知识文档","文档 #"+id);
    }

    private static void require(boolean found) {
        if (!found) throw BusinessException.of(ResultCode.NOT_FOUND,"知识库或文档不存在，或尚未处理完成");
    }

    private static BusinessException invalid(String message) {
        return BusinessException.of(ResultCode.PARAM_ERROR,message);
    }
}
