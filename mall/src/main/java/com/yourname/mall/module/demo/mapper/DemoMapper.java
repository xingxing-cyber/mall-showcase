package com.yourname.mall.module.demo.mapper;

import org.apache.ibatis.annotations.*;
import java.util.List;
import java.util.Map;

@Mapper
public interface DemoMapper {
    @Select("""
        SELECT EXISTS(SELECT 1 FROM `user` u LEFT JOIN demo_guest g ON g.user_id=u.id
                      WHERE u.username<>'admin' AND g.user_id IS NULL)
        """)
    boolean hasRegularUsers();

    @Insert("INSERT INTO login_event(username,success,device) VALUES(#{name},1,'演示站 · 一键体验')")
    void signIn(String name);
    @Delete("DELETE l FROM login_event l JOIN `user` u ON u.username=l.username WHERE u.id=#{uid} AND l.device='演示站 · 一键体验'")
    void removeSignIn(long uid);

    @Insert("""
        INSERT INTO coupon_campaign(title,kind,threshold_amount,discount,quota,claimed,enabled,starts,ends)
        VALUES('办公组合体验券','fixed',6000,100,1,1,0,NOW(),NOW()+INTERVAL 1 HOUR)
        """)
    void campaign();

    @Insert("""
        INSERT INTO demo_guest(user_id,campaign_id,expires_at)
        SELECT #{uid},id,ends FROM coupon_campaign WHERE id=#{campaign}
        """)
    void tag(@Param("uid") long uid, @Param("campaign") long campaign);

    @Insert("""
        INSERT INTO user_address(user_id,receiver,phone,province,city,district,detail,is_default)
        VALUES(#{uid},'体验访客','00000000000','示例省','云山市','湖滨区','体验路 1 号（虚构地址）',1)
        """)
    void address(long uid);

    @Insert("""
        INSERT INTO cart(user_id,spu_id,sku_id,quantity)
        SELECT #{uid},spu_id,id,1 FROM product_sku WHERE id IN (3,5) AND deleted=0
        """)
    void cart(long uid);

    // Only tagged synthetic identities, never another temporary guest or a username prefix.
    String SAMPLES="(SELECT user_id FROM demo_guest WHERE user_id BETWEEN -72 AND -1 AND campaign_id=user_id)";

    @Select("SELECT COUNT(*) FROM demo_guest WHERE user_id=#{id} AND user_id IN "+SAMPLES)
    int sample(long id);

    @Select("SELECT user_id FROM orders WHERE order_no=#{no} AND deleted=0 AND (user_id=#{uid} OR user_id IN "+SAMPLES+")")
    Long visibleOwner(long uid,String no);

    @Insert("""
        INSERT INTO orders(order_no,user_id,total_amount,pay_amount,status,receiver_info,remark,pay_time,ship_time,
                           receive_time,close_time,create_time,update_time)
        SELECT CONCAT(t.prefix,LPAD(a.user_id,17,'0')),a.user_id,s.price,s.price,t.state,
            JSON_OBJECT('receiver',a.receiver,'phone',a.phone,'province',a.province,'city',a.city,
                        'district',a.district,'detail',a.detail),'演示订单，不实际发货',
            t.placed+INTERVAL 2 MINUTE,IF(t.state IN (2,3),t.placed+INTERVAL 2 HOUR,NULL),
            IF(t.state=3,t.placed+INTERVAL 2 DAY,NULL),IF(t.state=5,t.placed+INTERVAL 4 HOUR,NULL),t.placed,
            CASE t.state WHEN 3 THEN t.placed+INTERVAL 2 DAY WHEN 5 THEN t.placed+INTERVAL 4 HOUR
                WHEN 6 THEN t.placed+INTERVAL 1 HOUR ELSE t.placed+INTERVAL 2 HOUR END
        FROM user_address a JOIN (
            SELECT 96 prefix,3 state,3 sku,NOW()-INTERVAL 10 DAY placed
            UNION ALL SELECT 97,5,5,NOW()-INTERVAL 6 DAY
            UNION ALL SELECT 98,6,4,NOW()-INTERVAL 1 DAY
            UNION ALL SELECT 99,2,1,NOW()-INTERVAL 8 HOUR
        ) t JOIN product_sku s ON s.id=t.sku WHERE a.user_id=#{uid} ORDER BY t.placed
        """)
    int examples(long uid);

    @Insert("""
        INSERT INTO order_item(order_id,order_no,spu_id,sku_id,product_name,product_image,sku_name,price,quantity,total_price,create_time)
        SELECT o.id,o.order_no,p.id,s.id,p.name,COALESCE(s.image,p.main_image),s.sku_name,s.price,1,s.price,o.create_time
        FROM orders o JOIN product_sku s ON s.id=CASE o.status WHEN 3 THEN 3 WHEN 5 THEN 5 WHEN 6 THEN 4 ELSE 1 END
        JOIN product_spu p ON p.id=s.spu_id WHERE o.user_id=#{uid}
        """)
    int exampleItems(long uid);

    @Insert("""
        INSERT INTO payment(order_id,order_no,pay_no,amount,status,callback_time,create_time,update_time)
        SELECT id,order_no,CONCAT('DEMO-',order_no),pay_amount,IF(status=5,3,1),pay_time,create_time,COALESCE(close_time,pay_time)
        FROM orders WHERE user_id=#{uid}
        """) void payments(long uid);
    @Insert("""
        INSERT INTO stock_record(sku_id,order_no,quantity,status,create_time,update_time)
        SELECT i.sku_id,o.order_no,i.quantity,IF(o.status=5,2,1),o.create_time,COALESCE(o.close_time,o.pay_time)
        FROM orders o JOIN order_item i ON i.order_id=o.id WHERE o.user_id=#{uid}
        """) void stock(long uid);
    @Insert("""
        INSERT INTO shipment(order_no,carrier,tracking,shipped)
        SELECT order_no,'示例速递',CONCAT('DEMO',order_no),ship_time FROM orders WHERE user_id=#{uid} AND ship_time IS NOT NULL
        """) void ship(long uid);
    @Insert("""
        INSERT INTO refund_request(order_no,prior_status,amount,reason,decision,reply,created,reviewed)
        SELECT order_no,1,pay_amount,IF(status=5,'选错了存储规格','想更换耳机颜色'),IF(status=5,1,0),
            IF(status=5,'发货前已拦截，模拟全额退款。',NULL),create_time+INTERVAL 1 HOUR,close_time
        FROM orders WHERE user_id=#{uid} AND status IN (5,6)
        """) void afterSales(long uid);
    @Insert("""
        INSERT INTO order_benefit(order_no,user_id,tier,member_discount,coupon_discount,points_used,earned,reversed)
        SELECT order_no,user_id,'普通会员',0,0,0,IF(status=3,FLOOR(pay_amount),0),status=5 FROM orders WHERE user_id=#{uid}
        """) void benefits(long uid);
    @Insert("""
        INSERT INTO reward_ledger(user_id,order_no,reason,points_delta,growth_delta,balance,created)
        SELECT o.user_id,o.order_no,'确认收货',b.earned,b.earned,b.earned,o.receive_time
        FROM orders o JOIN order_benefit b ON b.order_no=o.order_no WHERE o.user_id=#{uid} AND o.status=3
        """) void earned(long uid);
    @Insert("INSERT INTO reward_account(user_id,points,growth) SELECT user_id,balance,growth_delta FROM reward_ledger WHERE user_id=#{uid}")
    void account(long uid);
    @Insert("""
        INSERT INTO shop_message(recipient,kind,title,body,order_no,created)
        SELECT user_id,IF(status=5,'refund','shipment'),IF(status=5,'退款申请已通过','订单已发货'),
            IF(status=5,'已完成模拟退款，不涉及真实资金。',CONCAT('示例速递 · 运单号：DEMO',order_no)),order_no,COALESCE(close_time,ship_time)
        FROM orders WHERE user_id=#{uid} AND status IN (2,3,5) ORDER BY create_time
        """) void notifications(long uid);
    @Insert("""
        INSERT INTO message_read(user_id,message_id,read_at)
        SELECT recipient,id,created+INTERVAL 5 MINUTE FROM shop_message WHERE recipient=#{uid} AND created<NOW()-INTERVAL 2 DAY
        """) void reads(long uid);
    @Insert("""
        INSERT INTO product_mark(user_id,spu_id,kind,touched)
        SELECT #{uid},id,IF(id IN (8,14),'favorites','history'),NOW()-INTERVAL id MINUTE FROM product_spu
        WHERE id IN (1,3,8,13,14,16) AND deleted=0 AND status=1
        """) void preferences(long uid);

    @Select("SELECT order_no FROM orders WHERE user_id=#{uid} AND status=0 FOR UPDATE")
    List<String> pending(long uid);
    @Delete("DELETE FROM reward_ledger WHERE user_id=#{uid}") void removeLedger(long uid);
    @Delete("DELETE FROM reward_account WHERE user_id=#{uid}") void removeRewards(long uid);
    @Delete("DELETE FROM order_benefit WHERE user_id=#{uid}") void removeBenefits(long uid);
    @Delete("DELETE FROM message_read WHERE user_id=#{uid}") void removeReads(long uid);
    @Delete("DELETE FROM shop_message WHERE recipient=#{uid}") void removeInbox(long uid);
    @Delete("DELETE r FROM refund_request r JOIN orders o ON o.order_no=r.order_no WHERE o.user_id=#{uid}") void removeRefunds(long uid);
    @Delete("DELETE p FROM payment p JOIN orders o ON o.id=p.order_id WHERE o.user_id=#{uid}") void removePayments(long uid);
    @Delete("DELETE r FROM stock_record r JOIN orders o ON o.order_no=r.order_no WHERE o.user_id=#{uid}") void removeStock(long uid);

    @Select("""
        SELECT pay_no AS number, amount, status, callback_time AS paidAt FROM payment
        WHERE order_no=#{no} AND pay_type=1 AND status IN (1,3) ORDER BY id DESC LIMIT 1
        """) Map<String,Object> payment(String no);

    @Select("""
        SELECT m.content AS answer,t.version,t.message_id AS messageId,c.state,t.agent_id AS agentId,
               JSON_UNQUOTE(JSON_EXTRACT(t.summary,'$.name')) AS name,
               JSON_EXTRACT(t.summary,'$.elapsedMs') AS elapsedMs
        FROM ai_agent_trace t JOIN ai_chat_message m ON m.id=t.message_id JOIN ai_chat_session s ON s.id=m.session_id
        JOIN ai_cart_plan c ON c.id=t.message_id
        WHERE s.user_id=-1 AND c.user_id=s.user_id AND m.role='agent_assistant' AND s.title LIKE '【离线示例】%'
          AND EXISTS(SELECT 1 FROM demo_guest g WHERE g.user_id=s.user_id AND g.campaign_id=g.user_id)
        ORDER BY m.id LIMIT 1
        """) Map<String,Object> exampleRun();

    record Expired(long userId, long campaignId) {}
    @Select("""
        SELECT user_id,campaign_id FROM demo_guest WHERE user_id>0 AND expires_at<NOW()-INTERVAL 5 MINUTE
        ORDER BY expires_at,user_id LIMIT 50 FOR UPDATE SKIP LOCKED
        """)
    List<Expired> expired();

    @Delete("DELETE m FROM ai_chat_message m JOIN ai_chat_session s ON s.id=m.session_id WHERE s.user_id=#{uid}")
    void messages(long uid);
    @Delete("DELETE FROM ai_chat_session WHERE user_id=#{uid}") void sessions(long uid);
    @Delete("DELETE s FROM shipment s JOIN orders o ON o.order_no=s.order_no WHERE o.user_id=#{uid}")
    void shipments(long uid);
    @Delete("DELETE i FROM order_item i JOIN orders o ON o.id=i.order_id WHERE o.user_id=#{uid}")
    void items(long uid);
    @Delete("DELETE FROM orders WHERE user_id=#{uid}") void orders(long uid);
    @Delete("DELETE FROM cart WHERE user_id=#{uid}") void carts(long uid);
    @Delete("DELETE FROM user_address WHERE user_id=#{uid}") void addresses(long uid);
    @Delete("DELETE FROM product_mark WHERE user_id=#{uid}") void marks(long uid);
    @Delete("DELETE FROM user_coupon WHERE user_id=#{uid}") void coupons(long uid);
    @Delete("DELETE FROM demo_guest WHERE user_id=#{uid}") void untag(long uid);
    @Delete("DELETE FROM coupon_campaign WHERE id=#{id}") void removeCampaign(long id);
    @Delete("DELETE FROM `user` WHERE id=#{uid}") void removeUser(long uid);
}
