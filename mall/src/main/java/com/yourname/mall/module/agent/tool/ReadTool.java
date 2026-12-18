package com.yourname.mall.module.agent.tool;

import java.util.function.BiFunction;

/** 每个工具都是独立的 Spring Bean。身份由调用方注入，不属于模型的输入结构。 */
public record ReadTool<I,O>(String name, String label, String description, Class<I> input,
                            BiFunction<Long,I,O> handler) {}
