package com.yourname.mall.module.agent.dto;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.ai.tool.annotation.ToolParam;

import java.math.BigDecimal;
import java.util.List;

public final class ToolInputs {
    private ToolInputs() {}

    public record Search(
            @NotBlank @Size(max=80) @JsonPropertyDescription("商品名、分类或规格关键词，最长 80 字") String keyword,
            @ToolParam(required=false) @PositiveOrZero @Digits(integer=8,fraction=2)
            @JsonPropertyDescription("单件价格上限，单位元，可省略") BigDecimal maxPrice) {}

    public record Detail(@NotNull @Positive @JsonPropertyDescription("搜索返回的商品 ID，不是 SKU ID") Long spuId) {}
    public record Stock(@NotNull @Positive @JsonPropertyDescription("规格 ID") Long skuId,
                        @ToolParam(required=false) @Min(1) @Max(99) @JsonPropertyDescription("需要 1 至 99 件，默认 1 件") Integer quantity) {}
    public record Compare(@NotNull @Size(min=2,max=4) @JsonPropertyDescription("2 至 4 个不同的规格 ID，按输入顺序对比")
                          List<@Positive @NotNull Long> skuIds) {}
    public record Item(@NotNull @Positive @JsonPropertyDescription("在售规格 ID") Long skuId,
                       @NotNull @Min(1) @Max(99) @JsonPropertyDescription("数量，1 至 99 件") Integer quantity) {}
    public record Basket(@NotNull @Size(min=1,max=10) @JsonPropertyDescription("待结算的 1 至 10 个不同规格及数量")
                         List<@NotNull @Valid Item> items) {}
    public record Quote(@NotNull @Size(min=1,max=10) @JsonPropertyDescription("待结算的 1 至 10 个不同规格及数量")
                        List<@NotNull @Valid Item> items,
                        @ToolParam(required=false) @Positive @JsonPropertyDescription("本人已领取且可用于该组合的券 ID，默认不用券") Long couponId,
                        @ToolParam(required=false) @PositiveOrZero @JsonPropertyDescription("抵扣积分，默认 0") Long points,
                        @ToolParam(required=false) @PositiveOrZero @Digits(integer=8,fraction=2)
                        @JsonPropertyDescription("含运费的总预算，单位元；省略则不比较预算") BigDecimal budget) {}
}
