package com.yourname.mall.module.ai.service;

import com.yourname.mall.module.ai.mapper.ChatCardMapper;
import com.yourname.mall.module.order.enums.OrderStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/** 卡片和模型对话分离：按会话批量装配，历史记录不复用旧库存、价格或订单状态。 */
@Service
@RequiredArgsConstructor
public class ChatCards {
    private final ChatCardMapper mapper;
    public record Variant(long skuId, String skuName, BigDecimal price, int stock) {}
    public record Product(long spuId, String name, String image, List<Variant> variants) {}
    public record Order(String number, String status, BigDecimal amount, LocalDate date, String image, String items) {}

    void link(long message, boolean orders, List<Long> ids) {
        if (!ids.isEmpty()) mapper.link(message,orders,ids);
    }

    void attach(long uid, long session, Long message, Map<Long,Map<String,Object>> replies) {
        var products = new HashMap<Long,Map<Long,Product>>();
        for (var row : mapper.products(session,message)) {
            var product = products.computeIfAbsent(row.messageId(),k -> new LinkedHashMap<>())
                    .computeIfAbsent(row.spuId(),k -> new Product(k,row.name(),row.image(),new ArrayList<>()));
            product.variants().add(new Variant(row.skuId(),row.skuName(),row.price(),row.stock()));
        }
        products.forEach((id,group) -> replies.get(id).put("products",group.values()));
        var orders = new HashMap<Long,List<Order>>();
        for (var row : mapper.orders(uid,session,message)) {
            var state = OrderStatus.of(row.status());
            orders.computeIfAbsent(row.messageId(),k -> new ArrayList<>()).add(new Order(row.number(),
                    state==null ? "未知状态" : state.getDesc(),row.amount(),row.created().toLocalDate(),row.image(),row.items()));
        }
        orders.forEach((id,group) -> replies.get(id).put("orders",group));
    }
}
