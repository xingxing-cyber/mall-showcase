package com.yourname.mall.module.agent.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.admin.service.OperationLog;
import com.yourname.mall.module.agent.dto.AgentConfig;
import com.yourname.mall.module.agent.mapper.AgentMapper;
import com.yourname.mall.module.agent.mapper.AgentMapper.Row;
import com.yourname.mall.module.agent.vo.AgentCenter;
import com.yourname.mall.module.agent.vo.AgentCenter.*;
import com.yourname.mall.module.ai.mapper.ShoppingMapper;
import com.yourname.mall.module.ai.service.ShoppingTools;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AgentService {
    private final AgentMapper mapper;
    private final AgentBindings bindings;
    private final OperationLog logs;
    private final ObjectMapper json;
    private final ShoppingMapper products;

    private static BusinessException invalid(String message) {
        return BusinessException.of(ResultCode.PARAM_ERROR,message);
    }

    private String encode(AgentConfig config) {
        try { return json.writeValueAsString(config); }
        catch (JsonProcessingException e) { throw new IllegalStateException("无法保存智能体配置"); }
    }

    private AgentConfig decode(String text) {
        try { return json.readValue(text,AgentConfig.class); }
        catch (JsonProcessingException e) { throw new IllegalStateException("无法读取智能体配置"); }
    }

    private Row existing(Row row) {
        if (row==null) throw BusinessException.of(ResultCode.NOT_FOUND,"智能体不存在或已删除");
        return row;
    }

    private Row lock(long id, long revision) {
        Row row = existing(mapper.lock(id));
        if (revision!=row.revision()) throw invalid("其他页面已更新此智能体，请刷新后重试");
        return row;
    }

    @Transactional(readOnly=true)
    public AgentCenter center() {
        var options = bindings.options();
        var items = mapper.list().stream().map(row -> {
            var draft = decode(row.draft());
            var active = row.active()==null ? null : decode(row.active());
            return new Item(row.id(),row.revision(),draft,row.published(),row.enabled(),
                    active==null ? null : active.name(), !draft.equals(active),
                    active==null ? List.of() : options.problems(active,false));
        }).toList();
        return new AgentCenter(options.models(),options.knowledge(),AgentBindings.TOOLS,items);
    }

    @Transactional(readOnly=true)
    public List<Release> versions(long id, long before) {
        existing(mapper.find(id));
        return mapper.history(id,before).stream().map(v ->
                new Release(v.version(),decode(v.config()),v.restoredFrom(),v.created())).toList();
    }

    @Transactional
    public long create(AgentConfig config) {
        bindings.options().require(config,true);
        mapper.create(encode(config));
        long id = mapper.lastId();
        logs.record("智能体","新建草稿","#"+id);
        return id;
    }

    @Transactional
    public void save(long id, AgentConfig.Edit input) {
        var row = lock(id,input.revision());
        bindings.options().require(input.config(),true);
        mapper.update(id,encode(input.config()),row.published(),row.enabled(),false);
        logs.record("智能体","更新草稿","#"+id);
    }

    /** 回滚也追加一个版本，不覆盖草稿，不复用旧版本号，不自动启用。 */
    @Transactional
    public void publish(long id, long revision, Integer from) {
        var row = lock(id,revision);
        if (from!=null && (from<1 || from>=row.published())) throw invalid("请选择更早的发布版本");
        String text = from==null ? row.draft() : mapper.snapshot(id,from);
        if (text==null) throw invalid("历史版本不存在");
        var config = decode(text);
        bindings.options().require(config,false);
        if (row.active()!=null && config.equals(decode(row.active()))) throw invalid("与当前版本相同，无需发布");
        int version = row.published()+1;
        mapper.publish(id,version,text,from);
        mapper.update(id,row.draft(),version,row.enabled(),false);
        logs.record("智能体",from==null ? "发布版本" : "回滚版本","#"+id+" V"+version+(from==null ? "" : " ← V"+from));
    }

    @Transactional
    public void toggle(long id, AgentConfig.Switch input) {
        var row = lock(id,input.revision());
        if (input.enabled()) {
            if (row.active()==null) throw invalid("请先发布一个版本");
            bindings.options().require(decode(row.active()),false);
        }
        mapper.update(id,row.draft(),row.published(),input.enabled(),false);
        logs.record("智能体",input.enabled() ? "启用" : "停用","#"+id);
    }

    @Transactional
    public void delete(long id, long revision) {
        var row = lock(id,revision);
        if (row.enabled()) throw invalid("删除前请先停用智能体");
        mapper.update(id,row.draft(),row.published(),false,true);
        logs.record("智能体","删除智能体","#"+id);
    }

    public record DebugResult(int version, AgentConfig config, List<ShoppingTools.Product> products) {}

    @Transactional(readOnly=true)
    public DebugResult preview(AgentConfig.Preview input) {
        return check(0,input.config(),input.keyword());
    }

    @Transactional(readOnly=true)
    public DebugResult debug(long id, AgentConfig.Debug input) {
        var row = existing(mapper.find(id));
        if (!row.enabled()) throw invalid("智能体未启用");
        if (row.published()!=input.version()) throw invalid("发布版本已变化，请刷新后重试");
        return check(row.published(),decode(row.active()),input.keyword());
    }

    // 本地调试：一次请求只使用一个配置快照，不调用模型，也不执行任意客户端提供的工具名。
    private DebugResult check(int version, AgentConfig config, String keyword) {
        bindings.options().require(config,false);
        if (keyword==null || keyword.isBlank()) return new DebugResult(version,config,List.of());
        if (!config.tools().contains(AgentBindings.SEARCH)) throw invalid("该版本未授权商品搜索");
        var results = new ShoppingTools(products,json).searchProducts(keyword,null);
        return new DebugResult(version,config,results);
    }
}
