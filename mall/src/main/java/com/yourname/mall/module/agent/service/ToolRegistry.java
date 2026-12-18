package com.yourname.mall.module.agent.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.cfg.CoercionAction;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.type.LogicalType;
import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.agent.dto.ToolCall;
import com.yourname.mall.module.agent.tool.ReadTool;
import com.yourname.mall.module.agent.vo.AgentCenter.Tool;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.util.json.schema.JsonSchemaGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;
import java.util.concurrent.TimeUnit;

/** 白名单只来自后端 Bean；调试和后续任务执行共用同一个参数、授权、错误边界。 */
@Slf4j
@Service
public class ToolRegistry {
    public record Outcome(String tool, boolean success, int code, String message, long elapsedMs, Object output) {}
    private final Map<String,ReadTool<?,?>> tools;
    private final List<Tool> catalog;
    private final TransactionTemplate readOnly;
    private final Validator validator;
    private final ObjectMapper strict = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT,DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .withCoercionConfig(LogicalType.Textual, cfg -> cfg.setCoercion(CoercionInputShape.Integer,CoercionAction.Fail)
                    .setCoercion(CoercionInputShape.Float,CoercionAction.Fail).setCoercion(CoercionInputShape.Boolean,CoercionAction.Fail))
            .build();

    public ToolRegistry(List<ReadTool<?,?>> beans, Validator validator, PlatformTransactionManager tx) {
        this.validator = validator;
        this.readOnly = new TransactionTemplate(tx);
        readOnly.setReadOnly(true);
        var registered = new LinkedHashMap<String,ReadTool<?,?>>();
        var descriptors = new ArrayList<Tool>();
        for (var bean : beans) {
            if (!bean.name().matches("[a-z][a-zA-Z0-9]{0,39}") || registered.putIfAbsent(bean.name(),bean)!=null)
                throw new IllegalStateException("工具名称无效或重复："+bean.name());
            try {
                var schema = strict.readTree(JsonSchemaGenerator.generateForType(bean.input()));
                descriptors.add(new Tool(bean.name(),bean.label(),bean.description(),schema));
            } catch (JsonProcessingException e) { throw new IllegalStateException("工具参数描述生成失败",e); }
        }
        tools = Map.copyOf(registered);
        catalog = List.copyOf(descriptors);
    }

    public List<Tool> catalog() { return catalog; }

    private <I> Object invoke(ReadTool<I,?> tool, long user, JsonNode args) {
        I input;
        try {
            if (!args.isObject() || args.toString().length()>4096) throw invalid();
            input = strict.treeToValue(args,tool.input());
        } catch (JsonProcessingException | IllegalArgumentException e) { throw invalid(); }
        var errors = validator.validate(input);
        if (!errors.isEmpty()) {
            var error = errors.iterator().next();
            throw BusinessException.of(ResultCode.PARAM_ERROR,"参数 "+error.getPropertyPath()+"："+error.getMessage());
        }
        return readOnly.execute(status -> tool.handler().apply(user,input));
    }

    private static BusinessException invalid() {
        return BusinessException.of(ResultCode.PARAM_ERROR,"请核对工具参数的字段、类型和长度");
    }

    public Outcome run(long user, List<String> allowed, ToolCall call) {
        long start = System.nanoTime();
        try {
            var tool = tools.get(call.tool());
            if (tool==null || !allowed.contains(call.tool()))
                throw BusinessException.of(ResultCode.FORBIDDEN,"工具未注册或未获授权");
            Object output = invoke(tool,user,call.arguments());
            return new Outcome(call.tool(),true,0,"执行成功",elapsed(start),output);
        } catch (BusinessException e) {
            String message = e.getCode()==ResultCode.PRODUCT_OFF_SHELF ? "商品已下架，请更换规格" : e.getMessage();
            return new Outcome(call.tool(),false,e.getCode(),message,elapsed(start),null);
        } catch (RuntimeException e) {
            // 异常消息可能包含请求字段、SQL 或权益数据，日志只记录已注册名称和异常类型。
            log.error("只读工具执行异常: tool={}, error={}",call.tool(),e.getClass().getSimpleName());
            return new Outcome(call.tool(),false,ResultCode.SYSTEM_ERROR,"工具暂时不可用，请稍后再试",elapsed(start),null);
        }
    }

    private static long elapsed(long start) { return TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start); }
}
