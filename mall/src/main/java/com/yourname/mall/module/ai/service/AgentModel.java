package com.yourname.mall.module.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.yourname.mall.module.ai.service.AiUsage.*;
import com.yourname.mall.module.ai.service.ModelSettings.Profile;
import lombok.RequiredArgsConstructor;
import com.yourname.mall.module.guard.service.AiGuard;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.Exceptions;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeoutException;

/** 单轮函数调用协议：只取模型建议，不允许 SDK 自动调度工具或重试。 */
@Service
@RequiredArgsConstructor
public class AgentModel {
    private final ModelSettings settings;
    private final AiUsage usage;
    private final AiGuard guard;
    private final WebClient client = WebClient.builder().codecs(c -> c.defaultCodecs().maxInMemorySize(256*1024)).build();

    public record Reply(JsonNode message, int input, int output, int total, boolean truncated) {}

    public Reply next(Profile profile, List<Object> messages, List<Object> tools, int maxTokens, long deadline,
                      java.util.function.BiConsumer<Outcome,Sample> observe) {
        guard.reserveCall();
        var meter = new Meter();
        Outcome outcome = Outcome.FAILED;
        try {
            var body = Map.of("model",profile.model(),"messages",messages,"tools",tools,"stream",false,
                    "temperature",profile.temperature(),"max_tokens",maxTokens);
            var request = client.post().uri(profile.endpoint()+"/v1/chat/completions")
                    .headers(h -> h.setBearerAuth(settings.key(profile))).bodyValue(body);
            long remaining = Math.min(deadline-System.nanoTime(),Duration.ofSeconds(profile.timeoutSeconds()).toNanos());
            if (remaining<=0) throw new IllegalStateException(new TimeoutException());
            var response = request.retrieve().bodyToMono(JsonNode.class).timeout(Duration.ofNanos(remaining)).block();
            if (response==null) throw new IllegalStateException();
            var u = response.path("usage");
            int in = u.path("prompt_tokens").asInt(0), out = u.path("completion_tokens").asInt(0);
            int total = u.path("total_tokens").asInt(0);
            if (in<0 || out<0 || total<0 || Math.max(Math.max(in,out),total)>10000000) throw new IllegalStateException();
            // 单独一个分项不能当作完整用量或用来计价。额度控制仍使用下方返回的已知数值。
            if (u.path("prompt_tokens").isIntegralNumber() && u.path("completion_tokens").isIntegralNumber())
                meter.accept(in,out,total);
            else meter.accept(null,null,total);
            var choice = response.path("choices").path(0);
            var message = choice.path("message");
            if (!message.isObject() || !"assistant".equals(message.path("role").asText())) throw new IllegalStateException();
            outcome = Outcome.SUCCESS;
            return new Reply(message,in,out,meter.tokens(),"length".equals(choice.path("finish_reason").asText()));
        } catch (RuntimeException e) {
            if (Exceptions.unwrap(e) instanceof TimeoutException || e.getCause() instanceof TimeoutException)
                outcome = Outcome.TIMEOUT;
            else if (Thread.currentThread().isInterrupted()) outcome = Outcome.CANCELLED;
            throw new IllegalStateException(outcome.name());
        } finally {
            observe.accept(outcome,usage.record(profile,Scene.AGENT,meter,outcome));
        }
    }
}
