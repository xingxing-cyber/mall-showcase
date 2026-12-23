package com.yourname.mall.module.agent.service;

import com.yourname.mall.module.agent.dto.ToolInputs.*;
import com.yourname.mall.module.agent.tool.ReadTool;
import com.yourname.mall.module.benefit.service.BenefitService;
import com.yourname.mall.module.benefit.service.BenefitService.Coupon;
import com.yourname.mall.module.order.service.OrderService;
import com.yourname.mall.module.order.vo.SelectionItem;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PricingTools {
    private final OrderService orders;

    public record Coupons(int count, List<Coupon> coupons) {}
    public record Estimate(List<SelectionItem> items, BigDecimal totalAmount, BigDecimal memberDiscount,
                           BigDecimal couponDiscount, long pointsUsed, BigDecimal pointsDiscount,
                           BigDecimal freight, BigDecimal payAmount, BigDecimal budget,
                           Boolean withinBudget, BigDecimal overBudget) {}

    private List<OrderService.Line> lines(List<Item> items) {
        return items.stream().map(i -> new OrderService.Line(i.skuId(),i.quantity())).toList();
    }

    @Bean
    ReadTool<Basket,Coupons> getAvailableCoupons() {
        return new ReadTool<>("getAvailableCoupons","可用优惠券","查询当前账号已领且适用该商品组合的券，按实际可省金额列出前 10 张，不领券或用券。",
                Basket.class,(user,input) -> {
            var available = orders.quoteSelection(user,lines(input.items()),null,null).price().coupons();
            var best = available.stream().sorted(Comparator.comparing(Coupon::saving).reversed()
                    .thenComparingLong(Coupon::id)).limit(10).toList();
            return new Coupons(available.size(),best);
        });
    }

    @Bean
    ReadTool<Quote,Estimate> calculateOrderPrice() {
        return new ReadTool<>("calculateOrderPrice","结算试算","按当前账号试算会员优惠、指定券、指定积分及运费；可比较总预算。不创建订单。",
                Quote.class,(user,input) -> {
            var selection = orders.quoteSelection(user,lines(input.items()),input.couponId(),input.points());
            return estimate(selection.items(),selection.price(),input.budget());
        });
    }

    static Estimate estimate(List<SelectionItem> items,BenefitService.Quote q,BigDecimal budget) {
        return new Estimate(items,q.totalAmount(),q.memberDiscount(),q.couponDiscount(),
                q.pointsUsed(),q.pointsDiscount(),q.freight(),q.payAmount(),budget,
                budget==null ? null : q.payAmount().compareTo(budget)<=0,
                budget==null ? null : q.payAmount().subtract(budget).max(BigDecimal.ZERO));
    }
}
