package com.yourname.mall.module.agent.service;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.agent.dto.AgentConfig;
import com.yourname.mall.module.agent.mapper.AgentMapper;
import com.yourname.mall.module.agent.vo.AgentCenter.*;
import com.yourname.mall.module.ai.service.ModelSettings;
import com.yourname.mall.module.ai.service.RagService;
import com.yourname.mall.module.knowledge.service.KnowledgeIndexService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** 只返回可选项；发布、回滚、启用和调试均根据当前依赖重新校验，不能信任浏览器缓存。 */
@Service
@RequiredArgsConstructor
public class AgentBindings {
    private final ToolRegistry tools;
    private final ModelSettings models;
    private final RagService rag;
    private final KnowledgeIndexService indexes;
    private final AgentMapper mapper;

    // 同一配置原地更换服务地址或模型 ID 后，旧版本不能悄悄指向新的服务。密钥轮换不改变引用。
    private Model model(ModelSettings.Profile p) {
        try {
            byte[] key = (p.endpoint() + "\n" + p.model()).getBytes(StandardCharsets.UTF_8);
            String ref = p.id() + ":" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(key));
            return new Model(ref,p.label(),p.model(),p.maxTokens(),p.timeoutSeconds());
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    private Knowledge publishedKnowledge() {
        var cfg = rag.settings();
        if (!cfg.enabled() || cfg.baseId()==null || cfg.indexId()==null) return null;
        String name = mapper.baseName(cfg.baseId());
        if (name==null) return null;
        var state = indexes.status(cfg.baseId());
        if (!cfg.indexId().equals(state.indexId()) || !state.compatible() || !"READY".equals(state.status())
                || state.indexed()==0) return null;
        return new Knowledge(cfg.baseId(),cfg.indexId(),name);
    }

    ModelSettings.Profile resolve(String ref) {
        return models.catalog().profiles().stream().filter(p -> p.enabled() && p.kind()==ModelSettings.Kind.CHAT
                && model(p).ref().equals(ref)).findFirst().orElseThrow(() ->
                BusinessException.of(ResultCode.AI_DISABLED,"导购模型已变更，请切换普通客服"));
    }

    Options options() {
        var available = models.catalog().profiles().stream()
                .filter(p -> p.kind()==ModelSettings.Kind.CHAT && p.enabled()).map(this::model).toList();
        return new Options(available,publishedKnowledge(),tools.catalog());
    }

    record Options(List<Model> models, Knowledge knowledge, List<Tool> tools) {
        List<String> problems(AgentConfig config, boolean draft) {
            var issues = new ArrayList<String>();
            if (config.modelRef()==null) {
                if (!draft) issues.add("请选择已启用的对话模型");
            } else if (models.stream().noneMatch(m -> m.ref().equals(config.modelRef()))) {
                issues.add("模型不可用或已变更，请重新选择对话模型");
            }
            if (config.indexId()!=null && (knowledge==null || knowledge.indexId()!=config.indexId()))
                issues.add("知识索引未公开或已失效，请重新绑定或移除");
            if (new HashSet<>(config.tools()).size()!=config.tools().size()
                    || config.tools().stream().anyMatch(key -> tools.stream().noneMatch(t -> t.key().equals(key))))
                issues.add("工具不在允许列表中或重复授权");
            return issues;
        }

        void require(AgentConfig config, boolean draft) {
            var issues = problems(config,draft);
            if (!issues.isEmpty()) throw BusinessException.of(ResultCode.PARAM_ERROR,String.join("；",issues));
        }
    }
}
