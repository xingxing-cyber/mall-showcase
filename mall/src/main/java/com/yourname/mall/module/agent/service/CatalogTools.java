package com.yourname.mall.module.agent.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.agent.dto.ToolInputs.*;
import com.yourname.mall.module.agent.mapper.AgentProductMapper;
import com.yourname.mall.module.agent.mapper.AgentProductMapper.SkuRow;
import com.yourname.mall.module.agent.tool.ReadTool;
import com.yourname.mall.module.ai.mapper.ShoppingMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CatalogTools {
    private final ShoppingMapper search;
    private final AgentProductMapper products;
    private final ObjectMapper json;

    public record Match(long spuId, String name, BigDecimal minPrice, long totalStock, JsonNode variants) {}
    public record Variant(long skuId, String skuName, JsonNode attrs, BigDecimal price, int stock) {}
    public record Product(long spuId, String name, String subtitle, List<Variant> variants) {}
    public record Availability(long skuId, String name, String skuName, int stock, int quantity, boolean enough) {}
    public record Comparison(long spuId, String name, String subtitle, Variant variant, BigDecimal aboveLowest) {}

    private JsonNode parse(String text) {
        if (text==null) return json.createObjectNode();
        try { return json.readTree(text); }
        catch (JsonProcessingException e) { throw new IllegalStateException("商品规格数据异常"); }
    }

    private Variant variant(SkuRow s) {
        return new Variant(s.skuId(),s.skuName(),parse(s.attrs()),s.price(),s.stock());
    }

    @Bean
    ReadTool<Search,List<Match>> searchProducts() {
        return new ReadTool<>("searchProducts","商品搜索","按关键词和可选单价上限查在售有货商品，最多 5 件，返回商品和规格 ID。",
                Search.class,(user,input) -> {
            var cap = input.maxPrice()==null ? new BigDecimal("99999999.99") : input.maxPrice();
            return search.search(BigDecimal.ZERO,cap,input.keyword().strip()).stream().map(p ->
                    new Match(p.id(),p.name(),p.minPrice(),p.totalStock(),parse(p.variants()))).toList();
        });
    }

    @Bean
    ReadTool<Detail,Product> getProductDetail() {
        return new ReadTool<>("getProductDetail","商品详情","按商品 ID 获取商品介绍、规格、单价和库存，含缺货规格。",
                Detail.class,(user,input) -> {
            var rows = products.details(input.spuId());
            if (rows.isEmpty()) throw BusinessException.of(ResultCode.PRODUCT_NOT_FOUND,"商品不存在或已下架");
            var p = rows.get(0);
            return new Product(p.spuId(),p.name(),p.subtitle(),rows.stream().map(this::variant).toList());
        });
    }

    private List<SkuRow> selected(List<Long> ids) {
        if (new HashSet<>(ids).size()!=ids.size()) throw BusinessException.of(ResultCode.PARAM_ERROR,"请选择不同规格");
        var byId = products.variants(ids).stream().collect(Collectors.toMap(SkuRow::skuId,Function.identity()));
        if (byId.size()!=ids.size()) throw BusinessException.of(ResultCode.SKU_NOT_FOUND,"规格不存在或商品已下架");
        return ids.stream().map(byId::get).toList();
    }

    @Bean
    ReadTool<Stock,Availability> checkStock() {
        return new ReadTool<>("checkStock","库存查询","检查指定规格的可售库存是否满足数量，不锁库存。",
                Stock.class,(user,input) -> {
            var s = selected(List.of(input.skuId())).get(0);
            int qty = input.quantity()==null ? 1 : input.quantity();
            return new Availability(s.skuId(),s.name(),s.skuName(),s.stock(),qty,s.stock()>=qty);
        });
    }

    @Bean
    ReadTool<Compare,List<Comparison>> compareProducts() {
        return new ReadTool<>("compareProducts","商品对比","按指定顺序比较 2 至 4 个规格的属性、库存及与最低单价的差额。",
                Compare.class,(user,input) -> {
            var rows = selected(input.skuIds());
            var min = rows.stream().map(SkuRow::price).min(BigDecimal::compareTo).orElseThrow();
            return rows.stream().map(s -> new Comparison(s.spuId(),s.name(),s.subtitle(),variant(s),s.price().subtract(min))).toList();
        });
    }
}
