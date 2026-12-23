package com.yourname.mall.module.ai.service;

import com.yourname.mall.module.ai.service.AiUsage.*;

import lombok.RequiredArgsConstructor;
import com.yourname.mall.common.exception.GuardException;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeoutException;

@Service
@RequiredArgsConstructor
public class ModelProbe {
    private final ModelSettings settings;
    private final AiUsage usage;
    private final EmbeddingService embeddings;

    // 测试只访问明确选中的配置，不附上聊天记录、不切换到备用。
    public boolean test(Long id) {
        var p = settings.testProfile(id);
        if (p.kind()==ModelSettings.Kind.EMBEDDING) {
            try {
                embeddings.embed(p,List.of("测试"),0,Scene.TEST);
                return true;
            } catch (GuardException e) { throw e; }
            catch (RuntimeException e) { return false; }
        }
        Meter meter = new Meter();
        Outcome outcome = Outcome.FAILED;
        try {
            Mono<Boolean> probe=settings.client(p).prompt().user("请只回复 OK")
                        .options(OpenAiChatOptions.builder().maxTokens(Math.min(32,p.maxTokens())).streamUsage(true).build())
                        .stream().chatResponse().map(response->{
                            meter.track(response.getMetadata().getUsage());
                            return response.getResult()!=null && response.getResult().getOutput().getText()!=null
                                    && !response.getResult().getOutput().getText().isBlank();
                        }).reduce(false,(a,b)->a||b);
            if (Boolean.TRUE.equals(probe.timeout(Duration.ofSeconds(Math.min(10,p.timeoutSeconds()))).block())) outcome=Outcome.SUCCESS;
        } catch (GuardException e) { throw e; }
        catch (RuntimeException e) {
            if (reactor.core.Exceptions.unwrap(e) instanceof TimeoutException) outcome=Outcome.TIMEOUT;
        }
        usage.record(p,Scene.TEST,meter,outcome);
        return outcome==Outcome.SUCCESS;
    }
}

