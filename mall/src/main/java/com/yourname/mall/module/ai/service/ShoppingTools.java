package com.yourname.mall.module.ai.service;

import com.yourname.mall.module.ai.mapper.ShoppingMapper;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

/** 每轮独立实例。模型只能查询在售公开信息，不能指定用户或执行写操作。 */
@RequiredArgsConstructor
public class ShoppingTools {
    private final ShoppingMapper products;
    private final ObjectMapper json;
    private int calls;
    private final LinkedHashSet<Long> skuIds = new LinkedHashSet<>();

    public synchronized List<Long> cardIds() { return List.copyOf(skuIds); }

    public record Product(long id, String name, BigDecimal minPrice, long totalStock, JsonNode variants) {}

    @Tool(description="按品名、分类或规格和预算查在售商品。询问颜色、容量、版本、价格或库存时也用此工具。"
            + "variants 列出符合条件的有货规格，每项包含 skuName、attrs（如颜色、内存）、单价 price 和库存 stock。")
    public synchronized List<Product> searchProducts(
            @ToolParam(description="简短品名或分类，查全部颜色时只传品名，不限则为空字符串") String keyword,
            @ToolParam(required=false, description="最高预算，单位元；用户没有限定时省略") BigDecimal maxPrice) {
        if (++calls > 4) throw new IllegalStateException("本轮查询次数已用完");
        String term = Objects.toString(keyword, "").strip();
        if (term.length() > 80) return List.of();
        // 汇总和明细使用相同的过滤条件；LIMIT 限制商品数，不截断商品下的规格。
        var budget = maxPrice == null ? new BigDecimal("99999999.99") : maxPrice;
        return products.search(budget,term).stream().map(row -> {
            try {
                var variants = json.readTree(row.variants());
                // 仅采纳数据库查询返回的规格；卡片标识不经过模型，亦不解析回答中的链接。
                for (var variant : variants) skuIds.add(((ObjectNode)variant).remove("skuId").longValue());
                return new Product(row.id(),row.name(),row.minPrice(),row.totalStock(),variants);
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("商品规格解析失败",e);
            }
        }).toList();
    }
}
