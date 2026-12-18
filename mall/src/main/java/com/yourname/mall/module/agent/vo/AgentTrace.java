package com.yourname.mall.module.agent.vo;

import java.util.List;

/** 买家可见的真实动作，不保存模型内部推理、工具参数、查询结果或调用凭据。 */
public record AgentTrace(long id, int version, String name, String reason, int rounds, long elapsedMs,
                         List<Step> steps) {
    public record Step(int number, String label, boolean success, long elapsedMs) {}
}
