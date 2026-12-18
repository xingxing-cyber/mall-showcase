package com.yourname.mall.module.agent.vo;

import com.yourname.mall.module.agent.dto.AgentConfig;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDateTime;
import java.util.List;

public record AgentCenter(List<Model> models, Knowledge knowledge, List<Tool> tools, List<Item> agents) {
    public record Model(String ref, String label, String model, int maxTokens, int timeoutSeconds) {}
    public record Knowledge(long baseId, long indexId, String name) {}
    public record Tool(String key, String label, String description, JsonNode inputSchema) {}
    public record Item(long id, long revision, AgentConfig draft, int published, boolean enabled,
                       String publishedName, boolean exposed, boolean changed, List<String> problems) {}
    public record Release(int version, AgentConfig config, Integer restoredFrom, LocalDateTime created) {}
}
