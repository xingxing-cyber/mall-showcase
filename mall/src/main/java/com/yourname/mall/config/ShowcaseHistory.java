package com.yourname.mall.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yourname.mall.module.agent.dto.ToolCall;
import com.yourname.mall.module.agent.service.PricingTools.Estimate;
import com.yourname.mall.module.agent.service.ToolRegistry;
import com.yourname.mall.module.agent.vo.AgentTrace;
import com.yourname.mall.module.agent.vo.ExecutionEvent;
import com.yourname.mall.module.ai.service.ChatHistory;
import com.yourname.mall.module.ai.service.RagService;
import com.yourname.mall.module.benefit.service.BenefitService;
import com.yourname.mall.module.order.config.OrderProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/** Isolated showcase fixture. Never invokes checkout, payment, the message broker or a model. */
@Slf4j
@Component
@RequiredArgsConstructor
class ShowcaseHistory {
    private final JdbcTemplate db;
    private final ChatHistory chats;
    private final ShowcaseAssets assets;
    private final ToolRegistry tools;
    private final ObjectMapper json;
    private final TransactionTemplate tx;
    private final OrderProperties orders;
    @Value("${mall.demo.enabled:false}") private boolean demo;
    @Value("${mall.demo.seed-products:false}") private boolean seed;
    private volatile boolean ready;

    // The catalog runner calls refresh first. Keep the same bounded snapshot useful on long-lived deployments.
    @Scheduled(cron="0 5 0 * * *", zone="Asia/Shanghai")
    void rollDay() {
        if (ready) refresh();
    }

    void refresh() {
        if (!demo || !seed) return;
        tx.executeWithoutResult(status -> {
            // Serialize instances on a stable row. Marker and all children commit or roll back together.
            db.queryForObject("SELECT id FROM product_spu WHERE id=1 FOR UPDATE",Long.class);
            int count=db.queryForObject("SELECT COUNT(*) FROM demo_guest WHERE user_id BETWEEN -72 AND -1 AND campaign_id=user_id",Integer.class);
            if (count==0) {
                var prices=new HashMap<Integer,BigDecimal>();
                db.query("""
                    SELECT s.id,s.price FROM product_sku s JOIN product_spu p ON p.id=s.spu_id
                    WHERE s.id BETWEEN 1 AND 48 AND p.id=(s.id+1) DIV 2 AND p.main_image LIKE '/demo/%'
                    """, rs -> { prices.put(rs.getInt(1),rs.getBigDecimal(2)); });
                if (prices.size()!=48) throw new IllegalStateException("演示目录与预留的 48 个规格不匹配，请先核对商品 ID");
                db.update("INSERT IGNORE INTO shop_settings(id,name,logo,freight,timeout_seconds) VALUES(1,'优选商城','',0,?)",orders.getTimeoutSeconds());
                script("showcase-buyers");
                var day=db.queryForObject("SELECT CURRENT_DATE", LocalDate.class);
                new Timeline(prices).write(db,day);
                script("showcase-fulfillment");
                script("showcase-assistant");
                archiveQuote();
                assets.initialize();
            } else if (count!=72) {
                throw new IllegalStateException("演示历史不完整，请核对保留的样例账号，拒绝重复写入");
            }
            int ordersPresent=db.queryForObject("SELECT COUNT(*) FROM orders WHERE user_id BETWEEN -72 AND -1",Integer.class);
            if (ordersPresent!=240) throw new IllegalStateException("模拟订单数量不符，拒绝覆盖现有数据");
            Integer days=db.queryForObject("SELECT DATEDIFF(CURRENT_DATE,MAX(pay_time)) FROM orders WHERE user_id BETWEEN -72 AND -1",Integer.class);
            if (days!=null && days>0) script("showcase-calendar");
        });
        ready=true;
        log.info("Showcase history ready: 72 sample buyers, 240 orders (isolated rolling snapshot)");
    }

    // Store one real local tool execution. No pre-filled guest chats, fabricated model calls or token costs.
    private void archiveQuote() {
        long agent=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
        long buyer=-1;
        var basket=db.queryForList("""
            SELECT s.id AS skuId,1 AS quantity FROM product_sku s JOIN product_spu p ON p.id=s.spu_id
            WHERE p.status=1 AND p.deleted=0 AND s.deleted=0 AND s.stock>0 AND s.id<=48
            ORDER BY s.price,s.id LIMIT 1
            """);
        if (basket.isEmpty()) { log.warn("没有在售库存，跳过离线导购试算"); return; }
        var tool="calculateOrderPrice";
        var result=tools.run(buyer,List.of(tool),new ToolCall(tool,json.valueToTree(Map.of("items",basket))));
        if (!(result.output() instanceof Estimate quote)) { log.warn("离线导购试算未完成，错误码 {}",result.code()); return; }
        var line=quote.items().get(0);
        var step=new AgentTrace.Step(1,"结算试算",true,result.elapsedMs());
        var trace=new AgentTrace(agent,1,"预算试算 · 离线示例","DONE",0,result.elapsedMs(),List.of(step));
        var event=new ExecutionEvent("TOOL",0,step.label(),"SUCCESS",step.elapsedMs(),0,null,null,null,null);
        var saved=chats.save(chats.open(buyer,null),"【离线示例】"+line.name()+"一件多少钱？",
                line.name()+"（"+line.skuName()+"）× 1，按示例会员权益试算，应付 ¥"+quote.payAmount()+"，未下单。",0,false,
                new RagService.Evidence(null,List.of(),List.of(),null,""),List.of(line.skuId()),trace,List.of(),List.of(event));
        db.update("INSERT INTO ai_chat_feedback(message_id,rating) VALUES(?,'有帮助')",saved.get("messageId"));
        db.update("""
            INSERT INTO ai_cart_plan(id,display_id,user_id,session_id,agent_id,version,snapshot,state,expires_at,decided)
            SELECT id,id,?,session_id,?,1,?,'DECLINED',UNIX_TIMESTAMP(NOW())*1000+300000,NOW()
            FROM ai_chat_message WHERE id=?
            """,buyer,agent,json.valueToTree(quote.items()).toString(),saved.get("messageId"));
    }

    private void script(String name) {
        var sql=new ResourceDatabasePopulator(new ClassPathResource("db/"+name+".sql"));
        sql.setSqlScriptEncoding("UTF-8");
        sql.execute(Objects.requireNonNull(db.getDataSource()));
    }

    // Each buyer's purchases are spaced several days apart, so their previous rewards have settled.
    private static class Timeline {
        private final Map<Integer,BigDecimal> prices;
        private final long[] balances=new long[73];
        private final long[] growth=new long[73];
        private final List<Object[]> headers=new ArrayList<>(), lines=new ArrayList<>(),
                benefits=new ArrayList<>(), ledger=new ArrayList<>();
        private static final int[] AUDIO={3,4,23,24,25,26,27,28,29,30,43,44,45,46,47,48};

        Timeline(Map<Integer,BigDecimal> prices) { this.prices=prices; }

        private void entry(int buyer,String no,String reason,long points,long delta,LocalDateTime when) {
            if (points==0 && delta==0) return;
            balances[buyer]+=points;
            growth[buyer]+=delta;
            ledger.add(new Object[]{-buyer,no,reason,points,delta,balances[buyer],when});
        }

        private BigDecimal item(String no,int sku,int quantity,BigDecimal unit) {
            var subtotal=unit.multiply(BigDecimal.valueOf(quantity));
            lines.add(new Object[]{unit,quantity,subtotal,sku,no});
            return subtotal;
        }

        private static int state(int i,int age,boolean flash) {
            if (age<=1) return i%5==0 ? 6 : i%3==0 ? 2 : 1;
            if (age<=3) return i%4==0 ? 6 : 2;
            if (flash) return 3;
            if (i%11==0) return 4;
            return i%13==0 ? 5 : 3;
        }

        void write(JdbcTemplate db,LocalDate day) {
            for (int i=0;i<240;i++) {
                // 48 returning buyers plus 24 first-time shoppers spread across the reporting window.
                boolean newcomer=i>=48 && i%8==7-i/48;
                int buyer=newcomer ? 49+(i-48)/8 : 1+i%48;
                String no="8800000000000000"+(100+i);
                int age=29-(i*29/239);
                var at=day.minusDays(age).atTime(8+(i*11)%14,(i*17)%60,(i*41)%60);
                // Last group: in transit, waiting for dispatch, or a new refund request.
                if (i==239) at=day.atStartOfDay().minusMinutes(2);
                boolean flash=i>=80 && i<89;
                int state=state(i,age,flash);
                int sku=flash?27:1+(i*13+i/48*7)%48;
                if (i>=96 && i%4==0) sku=AUDIO[(i/4)%AUDIO.length];
                BigDecimal unit=prices.get(sku);
                if (flash) unit=unit.multiply(new BigDecimal("0.80")).setScale(2,RoundingMode.HALF_UP);
                BigDecimal total=item(no,sku,!flash && unit.intValue()<1000 && i%5==0?2:1,unit);
                if (!flash && i%5==1 && unit.intValue()>=1000) {
                    int extra=AUDIO[i%AUDIO.length];
                    total=total.add(item(no,extra,1,prices.get(extra)));
                }
                var tier=BenefitService.tier(growth[buyer]);
                var member=flash?total:total.multiply(BigDecimal.valueOf(tier.percent(),2)).setScale(2,RoundingMode.HALF_UP);
                boolean welcome=(i<48 || newcomer) && !flash && i%3!=0 && member.intValue()>=100;
                boolean seasonal=i>=96 && i<144 && !newcomer && !flash && member.intValue()>=500;
                Integer coupon=welcome?Integer.valueOf(-buyer):seasonal?Integer.valueOf(-101):null;
                var saving=BigDecimal.valueOf(welcome?10:seasonal?50:0);
                long used=flash || (i%3==1 && state!=5) ? 0 : Math.min(300,Math.min(balances[buyer],member.subtract(saving).movePointRight(2).longValue()/5));
                var quote=BenefitService.settle(total,tier,member,List.of(),saving,balances[buyer],used,BigDecimal.ZERO);
                var paid=state==4?null:at.plusMinutes(2);
                var shipped=state==1 || state==4 || age<=1 && state==6?null:at.plusHours(2);
                var received=state==3 || state==5 ? at.plusHours(30):null;
                var closed=state==4?at.plusMinutes(15):state==5?at.plusHours(73):null;
                var updated=closed!=null?closed:received!=null?received:shipped!=null?shipped:paid;
                headers.add(new Object[]{no,total,quote.payAmount(),state,flash?"模拟交易 · 限时秒杀":"模拟交易 · 不实际发货",paid,shipped,received,closed,at,updated,at.plusMinutes(30),-buyer});
                long earned=received==null?0:quote.payAmount().longValue();
                benefits.add(new Object[]{no,-buyer,tier.name(),quote.memberDiscount(),coupon,
                        welcome?"新客见面礼":seasonal?"数码焕新季":null,saving,used,earned,closed!=null});
                entry(buyer,no,"下单抵扣",-used,0,at);
                entry(buyer,no,"确认收货",earned,earned,received);
                if (closed!=null) {
                    entry(buyer,no,"抵扣返还",used,0,closed);
                    entry(buyer,no,"退款扣回赠分",-earned,-earned,closed);
                }
            }
            db.batchUpdate("""
                INSERT INTO orders(order_no,user_id,total_amount,pay_amount,status,receiver_info,remark,pay_time,ship_time,
                  receive_time,close_time,create_time,update_time,expire_time)
                SELECT ?,user_id,?,?,?,JSON_OBJECT('receiver',receiver,'phone',phone,'province',province,'city',city,
                  'district',district,'detail',detail),?,?,?,?,?,?,?,? FROM user_address WHERE user_id=? AND is_default=1
                """,headers);
            db.batchUpdate("""
                INSERT INTO order_item(order_id,order_no,spu_id,sku_id,product_name,product_image,sku_name,price,quantity,total_price,create_time)
                SELECT o.id,o.order_no,p.id,s.id,p.name,s.image,s.sku_name,?,?,?,o.create_time
                FROM orders o JOIN product_sku s ON s.id=? JOIN product_spu p ON p.id=s.spu_id WHERE o.order_no=?
                """,lines);
            db.batchUpdate("""
                INSERT INTO order_benefit(order_no,user_id,tier,member_discount,coupon_id,coupon_title,coupon_discount,points_used,earned,reversed)
                VALUES(?,?,?,?,?,?,?,?,?,?)
                """,benefits);
            db.batchUpdate("INSERT INTO reward_ledger(user_id,order_no,reason,points_delta,growth_delta,balance,created) VALUES(?,?,?,?,?,?,?)",ledger);
        }
    }
}
