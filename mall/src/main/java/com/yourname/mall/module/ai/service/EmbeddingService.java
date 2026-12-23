package com.yourname.mall.module.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.module.ai.service.AiUsage.*;
import com.yourname.mall.module.ai.service.ModelSettings.Profile;
import lombok.RequiredArgsConstructor;
import com.yourname.mall.module.guard.service.AiGuard;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeoutException;

@Service
@RequiredArgsConstructor
public class EmbeddingService {
    private final ModelSettings settings;
    private final AiUsage usage;
    private final AiGuard guard;
    private final WebClient client = WebClient.builder()
            .codecs(c -> c.defaultCodecs().maxInMemorySize(2 * 1024 * 1024)).build();

    public Profile profile(long id, String endpoint, String model) {
        var p = settings.testProfile(id);
        if (p.kind()!=ModelSettings.Kind.EMBEDDING) throw ModelSettings.invalid("请选择已启用的向量模型");
        if (!p.endpoint().equals(endpoint) || !p.model().equals(model))
            throw ModelSettings.invalid("向量模型配置已更改，请刷新后重建索引");
        return p;
    }

    // 连接测试保持单字符串协议；批量请求按服务端返回的 index 重排，不能依赖数组顺序。
    public float[][] embed(Profile p, List<String> texts, int dimensions, Scene scene) {
        return embed(p,texts,dimensions,scene,scene==Scene.TEST ? 10 : p.timeoutSeconds());
    }

    public float[][] embed(Profile p, List<String> texts, int dimensions, Scene scene, int timeoutCap) {
        guard.reserveCall();
        boolean test = scene==Scene.TEST;
        Meter meter = new Meter();
        Outcome outcome = Outcome.FAILED;
        try {
            var result = client.post().uri(p.endpoint()+"/v1/embeddings")
                    .headers(h -> h.setBearerAuth(settings.key(p)))
                    .bodyValue(Map.of("model",p.model(),"input",test ? texts.get(0) : texts))
                    .retrieve().bodyToMono(JsonNode.class)
                    .timeout(Duration.ofSeconds(Math.min(timeoutCap,p.timeoutSeconds()))).block();
            if (result==null) throw invalidResponse();
            var tokens = result.path("usage");
            meter.accept(tokens.path("prompt_tokens").asInt(),0,tokens.path("total_tokens").asInt());
            var vectors = parse(result.path("data"),texts.size(),dimensions);
            outcome = Outcome.SUCCESS;
            return vectors;
        } catch (BusinessException e) {
            throw e;
        } catch (RuntimeException e) {
            if (reactor.core.Exceptions.unwrap(e) instanceof TimeoutException) {
                outcome = Outcome.TIMEOUT;
                throw ModelSettings.invalid("向量模型响应超时，请检查服务或调整超时设置");
            }
            throw ModelSettings.invalid("向量请求失败，请检查模型连接、批量输入支持及额度");
        } finally {
            usage.record(p,scene,meter,outcome);
        }
    }

    private static float[][] parse(JsonNode data, int count, int dimensions) {
        if (!data.isArray() || data.size()!=count) throw invalidResponse();
        var vectors = new float[count][];
        for (var row : data) {
            var index = row.path("index");
            if (!(count==1 && index.isMissingNode()) && (!index.isIntegralNumber() || !index.canConvertToInt()))
                throw invalidResponse();
            int pos = index.asInt(0);
            if (pos<0 || pos>=count || vectors[pos]!=null) throw invalidResponse();
            var values = row.path("embedding");
            if (!values.isArray() || values.isEmpty() || values.size()>8192) throw invalidResponse();
            if (dimensions==0) dimensions = values.size();
            if (values.size()!=dimensions) throw ModelSettings.invalid("向量维度不一致，请检查模型并重建索引");
            float[] vector = new float[dimensions];
            double sum = 0;
            for (int i=0; i<dimensions; i++) {
                var value = values.get(i);
                if (!value.isNumber() || !Float.isFinite(value.floatValue())) throw invalidResponse();
                vector[i] = value.floatValue();
                sum += (double)vector[i]*vector[i];
            }
            if (sum==0) throw invalidResponse();
            double norm = Math.sqrt(sum);
            for (int i=0; i<dimensions; i++) vector[i] /= norm;
            vectors[pos] = vector;
        }
        return vectors;
    }

    private static BusinessException invalidResponse() {
        return ModelSettings.invalid("模型返回的向量无效，请检查接口、批次顺序和向量长度（最多 8192 维）");
    }
}
