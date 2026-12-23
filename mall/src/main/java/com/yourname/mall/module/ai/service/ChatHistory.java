package com.yourname.mall.module.ai.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yourname.mall.module.agent.vo.AgentTrace;
import com.yourname.mall.module.agent.vo.ExecutionEvent;
import com.yourname.mall.module.agent.mapper.ExecutionMapper;
import com.yourname.mall.module.agent.service.AgentService;
import com.yourname.mall.module.agent.service.CartPlanService;
import com.yourname.mall.module.order.vo.SelectionItem;
import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.ai.mapper.ChatHistoryMapper;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class ChatHistory {
    private final ChatHistoryMapper mapper;
    private final ChatCards cards;
    private final CartPlanService plans;
    private final ExecutionMapper executions;
    private final ObjectMapper json;

    public List<String> agentQuestions(Conversation chat, long agent, int version) {
        if (chat.id()==null) return List.of();
        var questions = mapper.agentQuestions(chat.id(),agent,version);
        Collections.reverse(questions);
        return questions;
    }

    @Transactional
    public void rate(long uid, long message, String rating) {
        if (mapper.ownedReply(uid,message)==0) throw BusinessException.of(ResultCode.NOT_FOUND,"回复不存在");
        mapper.rate(message,rating);
    }
    public record Conversation(long userId, String key, Long id, List<Message> context) {}

    public List<Map<String,Object>> sessions(long uid) {
        return mapper.sessions(uid);
    }

    private long owned(long uid, String key) {
        var rows = mapper.ownedId(uid, key);
        if (rows.isEmpty()) throw BusinessException.of(ResultCode.NOT_FOUND,"会话不存在");
        return rows.get(0);
    }

    @Transactional(readOnly=true)
    public List<Map<String,Object>> messages(long uid, String key) {
        long id = owned(uid,key);
        var messages = mapper.messages(id);
        var byMessage = new HashMap<Long,List<Source>>();
        for (var row : mapper.sources(id,null)) {
            byMessage.computeIfAbsent(row.messageId(),ignore -> new ArrayList<>()).add(source(row));
        }
        var replies = new HashMap<Long,Map<String,Object>>();
        for (var message : messages) {
            if (!"assistant".equals(message.get("role"))) {
                message.remove("messageId");
                continue;
            }
            long messageId = ((Number)message.get("messageId")).longValue();
            replies.put(messageId,message);
            var sources = byMessage.get(messageId);
            if (sources!=null) message.put("sources",sources);
        }
        for (var trace : mapper.traces(id)) {
            try { replies.get(trace.messageId()).put("agent",json.readValue(trace.summary(),AgentTrace.class)); }
            catch (JsonProcessingException e) { throw new IllegalStateException("导购摘要解析失败"); }
        }
        cards.attach(uid,id,null,replies);
        plans.attach(uid,id,replies);
        return messages;
    }

    public record Source(String filename, int seq, String content) {}
    private Source source(ChatHistoryMapper.SourceRow row) {
        return new Source(row.filename(),row.seq(),row.content());
    }

    public Conversation open(long uid, String key) {
        if (key == null || key.isBlank()) return new Conversation(uid,UUID.randomUUID().toString(),null,List.of());
        long id = owned(uid,key);
        // 本地订单问答保留在本人历史中，但不进入第三方模型的上下文。
        List<Message> context = new ArrayList<>();
        for (var row : mapper.context(id)) {
            context.add("user".equals(row.role()) ? new UserMessage(row.content()) : new AssistantMessage(row.content()));
        }
        Collections.reverse(context);
        return new Conversation(uid,key,id,context);
    }

    public record Review(String text,Map<String,Object> details) {}

    @Transactional
    public Review review(Conversation chat,String question,AgentService.Guide guide) {
        CartPlanService.Plan plan=null;
        if (chat.id()!=null) {
            mapper.touch(chat.id(),chat.userId());
            plan=plans.review(chat.userId(),chat.id(),mapper.lastAnswer(chat.id()),guide);
        }
        String text=plan==null ? "没有可直接沿用的试算清单，请先告诉我商品和数量，重新试算。"
                : "PENDING".equals(plan.state()) ? "还没有加购。请核对下方规格和数量，点击「确认加购」后才会写入购物车。"
                : "这份清单已处理或失效，请查看下方状态。需要新的清单请重新试算。";
        var trace=new AgentTrace(guide.id(),guide.version(),guide.name(),"CART_REVIEW",0,0,List.of());
        var details=save(chat,question,text,0,false,RagService.Evidence.ABSENT,List.of(),trace,List.of(),List.of());
        if (plan!=null) {
            long message=(long)details.get("messageId");
            plans.move(plan.id(),message);
            executions.link(message,plan.id());
            details.put("cartPlan",plan);
        }
        return new Review(text,details);
    }

    // 只落完整的问答对；网络等待期间不持有数据库事务。
    @Transactional
    public Map<String,Object> save(Conversation chat, String question, String answer, int tokens, boolean localOrder,
                             RagService.Evidence evidence, List<Long> cardIds) {
        return save(chat,question,answer,tokens,localOrder,evidence,cardIds,null,List.of(),List.of());
    }

    @Transactional
    public Map<String,Object> save(Conversation chat, String question, String answer, int tokens, boolean localOrder,
                                   RagService.Evidence evidence, List<Long> cardIds, AgentTrace trace, List<SelectionItem> items,
                                   List<ExecutionEvent> events) {
        Long id = chat.id();
        if (id == null) {
            String title = question.substring(0, question.offsetByCodePoints(0,Math.min(20,question.codePointCount(0,question.length()))));
            mapper.createSession(chat.userId(), chat.key(), title);
            id = owned(chat.userId(),chat.key());
        } else {
            mapper.touch(id, chat.userId());
        }
        String prefix = localOrder ? "order_" : trace!=null ? "agent_" : "";
        mapper.appendPair(id,prefix+"user",question,prefix+"assistant",answer,tokens);
        long message = mapper.lastAnswer(id);
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("messageId",message);
        if (trace!=null) {
            try { mapper.trace(message,trace.id(),trace.version(),json.writeValueAsString(trace)); }
            catch (JsonProcessingException e) { throw new IllegalStateException("导购摘要保存失败"); }
            try { executions.save(message,json.writeValueAsString(events)); }
            catch (JsonProcessingException e) { throw new IllegalStateException("执行记录保存失败"); }
            result.put("agent",trace);
            if (!items.isEmpty()) {
                var plan=plans.offer(chat.userId(),id,message,trace,items);
                if (plan!=null) result.put("cartPlan",plan);
            }
        }
        if (!cardIds.isEmpty()) {
            cards.link(message,localOrder,cardIds);
            cards.attach(chat.userId(),id,message,Map.of(message,result));
        }
        if (evidence.hits().isEmpty()) return result;
        int position = 0;
        for (var hit : evidence.hits()) {
            mapper.cite(message,++position,evidence.indexId(),hit.documentId(),hit.seq());
        }
        var sources = mapper.sources(id,message).stream().map(this::source).toList();
        if (!sources.isEmpty()) result.put("sources",sources);
        return result;
    }
}
