package com.yourname.mall.module.ai.service;

import com.yourname.mall.module.ai.mapper.OrderInquiryMapper;
import com.yourname.mall.module.order.enums.OrderStatus;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Pattern;

/** 个人订单只由本地服务读取和排版，不把结果作为模型工具输出。 */
@Service
@RequiredArgsConstructor
public class OrderInquiry {
    private static final Pattern NUMBER = Pattern.compile("(?<![0-9])[0-9]{15,32}(?![0-9])");
    private static final Pattern LOOKUP = Pattern.compile(
            "订单|定单|我的单|查.{0,3}单|我.{0,8}(买了|买过|下了|下过).{0,6}(什么|哪些|几单|多少单)|发货了[吗没]|到哪了");
    private static final Pattern ACTION = Pattern.compile(
            "(?<!已)(?:取消|删除|修改|退掉|确认收货)(?:这笔|这个|我的|该|一下|这条)?订单|"
            + "(?:帮我|替我|给我|我要|请)(?:直接|把这笔订单)?(?:取消|付款|退款|确认收货|支付)");
    private static final int LIMIT = 5;
    private final OrderInquiryMapper mapper;

    public record Query(String number, OrderStatus status, boolean action) {}

    public Query parse(String question) {
        String text = question.replaceAll("\\s+", "");
        var number = NUMBER.matcher(text);
        String no = number.find() ? number.group() : null;
        OrderStatus status = null;
        for (OrderStatus s : OrderStatus.values()) {
            if (text.contains(s.getDesc())) {
                status = s;
                break;
            }
        }
        if (text.matches(".*(待付款|未付款|未支付|没付款|没支付).*")) status = OrderStatus.PENDING_PAY;
        if (text.matches(".*(还没发货|未发货|没发货的).*")) status = OrderStatus.PENDING_SHIP;
        if (text.contains("已发货")) status = OrderStatus.PENDING_RECEIVE;
        if (no == null && status == null && !LOOKUP.matcher(text).find()) return null;
        // 指定单号时展示实际状态，不能因为用户猜测的状态不符而查不到。
        boolean action = ACTION.matcher(text).find();
        return new Query(no, no == null ? status : null, action);
    }

    public record Answer(String text, List<Long> ids) {
        public Answer(String text) { this(text,List.of()); }
    }

    public Answer answer(long userId, Query query) {
        if (query.action()) return new Answer("我只能帮你查询订单，不能代为操作。请在「我的订单」中打开对应订单办理。");
        // 本人订单只读取购买时快照，不向模型提供订单信息。
        Integer status = query.status()==null ? null : query.status().getCode();
        var matches = mapper.recent(userId,query.number(),status,LIMIT+1);
        var ids = matches.stream().limit(LIMIT).map(OrderInquiryMapper.OrderSummary::id).toList();
        var rows = matches.stream().limit(LIMIT).map(row -> {
            var state = OrderStatus.of(row.status());
            return row.created().toLocalDate() + " · " + (state == null ? "未知状态" : state.getDesc())
                    + " · ¥" + row.amount().toPlainString()
                    + "\n" + row.items() + "\n订单号：" + row.number();
        }).toList();
        String label = (query.status() == null ? "" : query.status().getDesc()) + "订单";
        if (rows.isEmpty()) return new Answer(query.number() == null ? "你目前没有" + label + "。"
                : "当前账号下没有找到这笔订单，请核对订单号。");
        if (query.number() != null) return new Answer(rows.get(0),ids);
        boolean more = matches.size() > LIMIT;
        String heading = more ? "最近 " + LIMIT + " 笔" : "你有 " + rows.size() + " 笔";
        return new Answer(heading + label + "：\n\n" + String.join("\n\n", rows)
                + (more ? "\n\n更多记录请查看「我的订单」。" : ""), ids);
    }
}
