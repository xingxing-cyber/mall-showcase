package com.yourname.mall.module.knowledge.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.yourname.mall.module.knowledge.enums.SearchMode;
import jakarta.validation.constraints.*;

public record KnowledgeSearchDTO(@Positive Long indexId, @NotBlank @Size(max=500) String query,
                                 @NotNull @Min(1) @Max(10) Integer topK,
                                 @DecimalMin("-1") @DecimalMax("1") Double minScore, SearchMode mode,
                                 @Min(1) @Max(99) Integer keywordWeight) {
    public KnowledgeSearchDTO {
        // B2 客户端没有 mode，保持原来的纯向量语义。
        if (mode==null) mode=SearchMode.VECTOR;
        if (keywordWeight==null) keywordWeight=55;
    }

    @JsonIgnore
    @AssertTrue(message="向量和混合检索需要索引及最低相似度")
    public boolean isValidSearch() {
        return mode==SearchMode.KEYWORD || (indexId!=null && minScore!=null && Double.isFinite(minScore));
    }
}
