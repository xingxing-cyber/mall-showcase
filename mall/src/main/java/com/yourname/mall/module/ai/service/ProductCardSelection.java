package com.yourname.mall.module.ai.service;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Pattern;

/** 工具的搜索结果只是候选集。回答结束后才从本轮查到的 SKU 中选卡，不解析模型生成的 ID 或链接。 */
final class ProductCardSelection {
    private record Sku(long id, String name, BigDecimal price) {}
    private record Candidate(String name, Map<Long,Sku> skus) {}
    private final Map<Long,Candidate> candidates = new LinkedHashMap<>();
    private static final Pattern FORMATTING = Pattern.compile("[\\s*`]+",Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern PRICE = Pattern.compile("[¥￥]([0-9]+(?:\\.[0-9]+)?)|(?<![0-9.])([0-9]+(?:\\.[0-9]+)?)元");

    private static String normalize(String text) {
        return FORMATTING.matcher(text).replaceAll("").toLowerCase(Locale.ROOT);
    }

    void add(long spu, String name, long sku, String skuName, BigDecimal price) {
        candidates.computeIfAbsent(spu,k -> new Candidate(normalize(name),new LinkedHashMap<>()))
                .skus().put(sku,new Sku(sku,normalize(skuName),price));
    }

    List<Long> select(String answer) {
        if (candidates.isEmpty()) return List.of();
        String text = normalize(answer).replaceAll("(?<=\\d)[,，](?=\\d{3}(?!\\d))", "");
        var prices = new TreeSet<BigDecimal>();
        var match = PRICE.matcher(text);
        while (match.find()) prices.add(new BigDecimal(match.group(1)!=null ? match.group(1) : match.group(2)));
        var named = candidates.values().stream().filter(p -> !p.name().isEmpty() && text.contains(p.name()))
                .sorted(Comparator.comparingInt(p -> text.indexOf(p.name()))).toList();
        // 单品追问常只答“银灰色 5999 元”，不重复商品名；多款候选时不能仅凭同价或同色猜商品。
        if (named.isEmpty() && candidates.size()!=1) return List.of();
        var ids = new ArrayList<Long>();
        for (var product : named.isEmpty() ? candidates.values() : named) {
            var variants = product.skus().values();
            var quoted = variants.stream().filter(s -> prices.contains(s.price())).toList();
            var specified = variants.stream().filter(s -> !s.name().isEmpty() && text.contains(s.name())).toList();
            if (!quoted.isEmpty()) {
                for (var sku : quoted) ids.add(sku.id());
            } else if (!specified.isEmpty()) {
                for (var sku : specified) ids.add(sku.id());
            } else if (!named.isEmpty()) {
                ids.addAll(product.skus().keySet());
            }
        }
        return ids;
    }
}
