package com.yourname.mall.module.agent.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.agent.dto.AgentConfig;
import com.yourname.mall.module.agent.dto.ToolCall;
import com.yourname.mall.module.agent.service.ToolRegistry.Outcome;
import com.yourname.mall.module.agent.vo.AgentCenter.Tool;
import com.yourname.mall.module.ai.service.ShoppingTools;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AgentDebugService {
    private final AgentService agents;
    private final ToolRegistry tools;
    private final ObjectMapper json;

    public record DebugResult(int version, AgentConfig config, List<ShoppingTools.Product> products, Outcome execution) {}

    // 超管独立试用不依赖模型；此入口不对买家开放，也不代表某个已发布角色的授权。
    public Outcome standalone(ToolCall call) {
        return tools.run(UserContext.requireUserId(),tools.catalog().stream().map(Tool::key).toList(),call);
    }

    public DebugResult preview(AgentConfig.Preview input) {
        return check(0,agents.preview(input.config()),input.keyword(),input.call());
    }

    public DebugResult published(long id, AgentConfig.Debug input) {
        return check(input.version(),agents.published(id,input.version()),input.keyword(),input.call());
    }

    private DebugResult check(int version, AgentConfig config, String keyword, ToolCall call) {
        if (keyword==null || keyword.isBlank()) {
            var result = call==null ? null : tools.run(UserContext.requireUserId(),config.tools(),call);
            return new DebugResult(version,config,List.of(),result);
        }
        // 兼容 C1 的关键词调试协议，也必须经过注册表和当前版本的授权校验。
        if (call!=null) throw BusinessException.of(ResultCode.PARAM_ERROR,"一次只能调试一个工具");
        var search = new ToolCall("searchProducts",json.createObjectNode().put("keyword",keyword));
        var result = tools.run(UserContext.requireUserId(),config.tools(),search);
        if (!result.success()) throw BusinessException.of(ResultCode.PARAM_ERROR,result.message());
        var products = ((List<?>)result.output()).stream().map(CatalogTools.Match.class::cast)
                .map(p -> new ShoppingTools.Product(p.spuId(),p.name(),p.minPrice(),p.totalStock(),p.variants())).toList();
        return new DebugResult(version,config,products,null);
    }
}
