package com.yourname.mall.module.knowledge.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record SearchHitVO(long documentId, String filename, int seq, String content, double score,
                          Double similarity, Double keywordScore) {
    public SearchHitVO(long documentId, String filename, int seq, String content, double score) {
        this(documentId,filename,seq,content,score,null,null);
    }
}
