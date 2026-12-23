package com.yourname.mall.module.agent.vo;

import java.math.BigDecimal;

/** 只记录服务端标识、结果码、耗时及用量，不包含模型或买家提供的原文。 */
public record ExecutionEvent(String kind, int round, String label, String outcome, long elapsedMs,
                             Integer code, Integer inputTokens, Integer outputTokens, Integer totalTokens,
                             BigDecimal cost) {}
