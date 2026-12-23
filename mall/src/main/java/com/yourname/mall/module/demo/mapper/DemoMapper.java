package com.yourname.mall.module.demo.mapper;

import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface DemoMapper {
    @Select("""
        SELECT EXISTS(SELECT 1 FROM `user` u LEFT JOIN demo_guest g ON g.user_id=u.id
                      WHERE u.username<>'admin' AND g.user_id IS NULL)
        """)
    boolean hasRegularUsers();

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

    @Insert("""
        INSERT INTO orders(order_no,user_id,total_amount,pay_amount,status,receiver_info,remark,pay_time,ship_time)
        SELECT #{no},a.user_id,s.price,s.price,2,
            JSON_OBJECT('receiver',a.receiver,'phone',a.phone,'province',a.province,'city',a.city,
                        'district',a.district,'detail',a.detail),'演示订单，不实际发货',NOW(),NOW()
        FROM user_address a JOIN product_sku s ON s.id=1 WHERE a.user_id=#{uid}
        """)
    int order(@Param("uid") long uid, @Param("no") String no);

    @Insert("""
        INSERT INTO order_item(order_id,order_no,spu_id,sku_id,product_name,product_image,sku_name,price,quantity,total_price)
        SELECT o.id,o.order_no,p.id,s.id,p.name,p.main_image,s.sku_name,s.price,1,s.price
        FROM orders o JOIN product_sku s ON s.id=1 JOIN product_spu p ON p.id=s.spu_id WHERE o.order_no=#{no}
        """)
    int item(String no);

    @Insert("INSERT INTO shipment(order_no,carrier,tracking) VALUES(#{no},'示例速递',CONCAT('DEMO',#{no}))")
    void ship(String no);

    record Counts(long guests, long orders, long products) {}
    @Select("""
        SELECT (SELECT COUNT(*) FROM demo_guest WHERE expires_at>NOW()) guests,
               (SELECT COUNT(*) FROM orders o JOIN demo_guest g ON g.user_id=o.user_id WHERE g.expires_at>NOW()) orders,
               (SELECT COUNT(*) FROM product_spu WHERE status=1 AND deleted=0) products
        """)
    Counts counts();

    record Expired(long userId, long campaignId) {}
    @Select("""
        SELECT user_id,campaign_id FROM demo_guest WHERE expires_at<NOW()-INTERVAL 5 MINUTE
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
