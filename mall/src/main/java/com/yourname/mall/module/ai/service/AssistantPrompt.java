package com.yourname.mall.module.ai.service;

import com.yourname.mall.module.admin.service.OperationLog;
import com.yourname.mall.module.ai.mapper.PromptMapper;

import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class AssistantPrompt {
    private final PromptMapper mapper;
    private final OperationLog logs;
    private static final String DEFAULT = "你是商城客服。简明、友好地用中文回应，步骤和要点分行列出。需要推荐商品时，先了解顾客的预算和偏好。";
    public record Revision(@NotBlank @Size(max=4000) String content, @NotNull Long version) {}

    public String active() {
        return mapper.active()
                .stream().findFirst().orElse(DEFAULT);
    }
    public Map<String,Object> history() {
        return Map.of("original",DEFAULT,"versions",mapper.history());
    }
    @Transactional
    public void publish(Revision revision) {
        mapper.lockRouting();
        long latest = mapper.latest();
        if (latest!=revision.version) throw ModelSettings.invalid("提示词已更新，请刷新后重新编辑");
        mapper.publish(revision.content.strip());
        logs.record("AI 管理","发布客服提示词","版本 #"+mapper.lastId());
    }
}
