package com.yourname.mall.module.ai.service;

import com.yourname.mall.module.ai.mapper.ShoppingMapper;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/** 每轮独立实例。模型只能查询在售公开信息，不能指定用户或执行写操作。 */
public class ShoppingTools {
    private final ShoppingMapper products;
    private final ObjectMapper json;
    private final ProductCardSelection cards = new ProductCardSelection();
    private int calls;
    private final BigDecimal floor, ceiling;
    private static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");
    // 只兜底本轮明确的单价区间，不把尺寸、刷新率或整套预算当成单品价格。
    private static final String AMOUNT = "([0-9]{1,8}(?:\\.[0-9]{1,2})?)";
    private static final Pattern RANGE = Pattern.compile("(?<![0-9.])(预算|单价|价格|[￥¥])?[为是在：:\\s]*" + AMOUNT
            + "\\s*(?:元|块)?\\s*[-—~～至到]\\s*[￥¥]?\\s*" + AMOUNT + "(?![0-9.])\\s*(元|块)?");
    private static final Pattern TOTAL = Pattern.compile("总预算|一共|合计|总价|一套|组合|搭配");

    ShoppingTools(ShoppingMapper products, ObjectMapper json, String question) {
        this.products = products;
        this.json = json;
        var range = RANGE.matcher(question);
        if (!TOTAL.matcher(question).find() && range.find() && (range.group(1)!=null || range.group(4)!=null)) {
            var low = new BigDecimal(range.group(2));
            var high = new BigDecimal(range.group(3));
            if (low.compareTo(high)<=0 && !range.find()) {
                floor = low;
                ceiling = high;
                return;
            }
        }
        floor = BigDecimal.ZERO;
        ceiling = MAX_PRICE;
    }

    synchronized List<Long> cardIds(String answer) { return cards.select(answer); }

    public record Product(long id, String name, BigDecimal minPrice, long totalStock, JsonNode variants) {}

    @Tool(description="按品名、分类或规格和单价区间查在售商品。询问颜色、容量、版本、价格或库存时也用此工具。"
            + "variants 列出符合条件的有货规格，每项包含 skuName、attrs（如颜色、内存）、单价 price 和库存 stock。")
    public synchronized List<Product> searchProducts(
            @ToolParam(description="简短品名或分类，查全部颜色时只传品名，不限则为空字符串") String keyword,
            @ToolParam(required=false, description="最高单价（含），单位元；用户没有限定时省略") BigDecimal maxPrice,
            @ToolParam(required=false, description="最低单价（含），单位元；用户没有限定时省略") BigDecimal minPrice) {
        if (++calls > 4) throw new IllegalStateException("本轮查询次数已用完");
        String term = Objects.toString(keyword, "").strip();
        if (term.length() > 80) return List.of();
        // 汇总和明细使用相同的过滤条件；LIMIT 限制商品数，不截断商品下的规格。
        var low = minPrice==null ? floor : floor.max(minPrice);
        var high = maxPrice==null ? ceiling : ceiling.min(maxPrice);
        if (low.compareTo(high)>0) return List.of();
        return products.search(low,high,term).stream().map(row -> {
            try {
                var variants = json.readTree(row.variants());
                for (var variant : variants) {
                    long sku = ((ObjectNode)variant).remove("skuId").longValue();
                    cards.add(row.id(),row.name(),sku,variant.path("skuName").asText(),variant.path("price").decimalValue());
                }
                return new Product(row.id(),row.name(),row.minPrice(),row.totalStock(),variants);
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("商品规格解析失败",e);
            }
        }).toList();
    }
}
