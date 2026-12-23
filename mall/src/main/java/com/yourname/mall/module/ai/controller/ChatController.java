package com.yourname.mall.module.ai.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.common.exception.GuardException;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.ai.dto.Question;
import com.yourname.mall.module.ai.dto.ChatFeedback;
import com.yourname.mall.module.ai.service.ChatHistory;
import com.yourname.mall.module.ai.service.ChatService;
import com.yourname.mall.module.agent.service.AgentService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.*;
import java.time.Duration;
import java.util.*;

@Slf4j
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class ChatController {
    private final ChatService service;
    private final ChatHistory history;
    private final AgentService agents;

    @GetMapping("/guides")
    public Result<?> guides() { return Result.success(agents.guides()); }

    @GetMapping("/sessions")
    public Result<?> sessions() { return Result.success(history.sessions(UserContext.requireUserId())); }

    @GetMapping("/sessions/{key}/messages")
    public Result<?> messages(@PathVariable String key) {
        return Result.success(history.messages(UserContext.requireUserId(),key));
    }

    @PutMapping("/messages/{id}/feedback")
    public Result<Void> feedback(@PathVariable long id, @Valid @RequestBody ChatFeedback input) {
        history.rate(UserContext.requireUserId(),id,input.rating());
        return Result.success();
    }

    @PostMapping("/chat")
    public Result<?> chat(@RequestBody @Valid Question input) {
        var turn = service.prepare(input);
        try {
            turn.responses().blockLast(Duration.ofSeconds(130));
            Map<String,Object> result = new LinkedHashMap<>();
            result.put("sessionKey",turn.key());
            result.put("content",turn.answer().toString());
            result.putAll(turn.details());
            return Result.success(result);
        } catch (GuardException e) {
            throw e;
        } catch (RuntimeException e) {
            log.warn("客服调用失败: {}",e.getClass().getSimpleName());
            return Result.fail("智能客服暂时不可用，请稍后再试");
        }
    }

    @PostMapping("/chat/stream")
    public SseEmitter stream(@RequestBody @Valid Question input) {
        SseEmitter out = new SseEmitter(135000L);
        var turn = service.prepare(input,step -> send(out,"step",step));
        var task = turn.responses().subscribe(
            text -> send(out,"delta",text), error -> {
                log.warn("流式客服中断: {}",error.getClass().getSimpleName());
                try { send(out,"failure",error instanceof GuardException ? error.getMessage() : "智能客服暂时不可用，请稍后再试"); }
                finally { out.complete(); }
            }, () -> {
                try {
                    var meta = new LinkedHashMap<>(turn.details());
                    var sources = meta.remove("sources");
                    if (sources!=null) send(out,"sources",sources);
                    send(out,"meta",meta);
                    send(out,"done",turn.key());
                } finally { out.complete(); }
            });
        out.onTimeout(task::dispose);
        out.onCompletion(task::dispose);
        out.onError(e -> task.dispose());
        return out;
    }

    private static void send(SseEmitter out,String type,Object data) {
        try { out.send(SseEmitter.event().name(type).data(Map.of("value",data))); }
        catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
