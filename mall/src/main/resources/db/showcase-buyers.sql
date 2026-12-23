-- Only invoked by ShowcaseHistory inside the isolated showcase transaction, after the 48 SKU catalog.
SET NAMES utf8mb4;

-- Reserved identities have no password or sign-in path. Each owns a private welcome voucher.
INSERT INTO `user`(id,username,password,nickname,status,create_time)
WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM seq WHERE n<72)
SELECT -n,CONCAT('sample_',LPAD(n,3,'0')),'!',
    CONCAT(ELT(1+(n-1) DIV 9,'林','陈','苏','许','陆','江','顾','周'),
           ELT(1+MOD(n-1,9),'知夏','远航','青禾','向晚','小满','云帆','一诺','明川','星野')),
    0,CURRENT_DATE-INTERVAL 31 DAY FROM seq;
INSERT INTO account_version(user_id,version) SELECT id,0 FROM `user` WHERE id BETWEEN -72 AND -1;
INSERT INTO coupon_campaign(id,title,kind,threshold_amount,discount,quota,claimed,enabled,starts,ends)
SELECT id,'新客见面礼','fixed',100,10,1,1,0,CURRENT_DATE-INTERVAL 31 DAY,CURRENT_DATE+INTERVAL 1 DAY
FROM `user` WHERE id BETWEEN -72 AND -1;
INSERT INTO demo_guest(user_id,campaign_id,expires_at)
SELECT id,id,'9999-12-31 00:00:00' FROM `user` WHERE id BETWEEN -72 AND -1;
INSERT INTO user_address(user_id,receiver,phone,province,city,district,detail,is_default)
SELECT id,nickname,'00000000000','示例省',ELT(1+MOD(-id,5),'云山市','星港市','清溪市','海棠市','望川市'),
    ELT(1+MOD(-id,3),'西湖区','滨河区','新城区'),CONCAT('演示街 ', -id,' 号（虚构地址）'),1
FROM `user` WHERE id BETWEEN -72 AND -1;
INSERT INTO coupon_campaign(id,title,kind,threshold_amount,discount,quota,claimed,enabled,starts,ends) VALUES
(-101,'数码焕新季','fixed',500,50,100,72,1,CURRENT_DATE-INTERVAL 23 DAY,CURRENT_DATE+INTERVAL 3 DAY),
(-102,'周末听音计划','percent',200,95,50,0,1,CURRENT_DATE+INTERVAL 2 DAY,CURRENT_DATE+INTERVAL 5 DAY),
(-103,'开学装备补贴','fixed',3000,150,30,30,1,CURRENT_DATE-INTERVAL 15 DAY,CURRENT_DATE-INTERVAL 2 DAY);
INSERT INTO user_coupon(user_id,campaign_id,claimed_at)
SELECT id,id,create_time FROM `user` WHERE id BETWEEN -72 AND -1
UNION ALL SELECT id,-101,CURRENT_DATE-INTERVAL 22 DAY FROM `user` WHERE id BETWEEN -72 AND -1
UNION ALL SELECT id,-103,CURRENT_DATE-INTERVAL 12 DAY FROM `user` WHERE id BETWEEN -30 AND -1;

INSERT INTO home_banner(spu_id,title,subtitle,image,sort_order)
SELECT id,CASE id WHEN 16 THEN '把远方拉近' WHEN 8 THEN '轻装去办公' ELSE '戴上耳机，进入现场' END,
    subtitle,main_image,FIELD(id,16,8,15) FROM product_spu WHERE id IN (16,8,15);
INSERT INTO shop_message(kind,title,body,created) VALUES
('notice','选耳机，先看佩戴方式','耳机音响分类支持按入耳式、半入耳式、头戴式和耳挂式筛选，还可以按主打功能缩小范围。',CURRENT_DATE-INTERVAL 5 DAY),
('notice','试算你的办公组合','体验账户已放入笔记本和耳机。打开购物车，选择满 6000 减 100 的办公组合体验券试算。',CURRENT_DATE-INTERVAL 2 DAY),
('notice','欢迎体验优选商城','商品、交易与物流均为模拟数据，提交订单不会真实扣款或发货。请勿填写真实个人信息。',CURRENT_DATE);

INSERT INTO flash_sale(id,sku_id,list_price,price,quota,held,starts,ends)
SELECT -1,id,price,ROUND(price*0.8,2),12,9,CURRENT_DATE-INTERVAL 21 DAY,CURRENT_DATE-INTERVAL 17 DAY FROM product_sku WHERE id=27
UNION ALL SELECT -2,id,price,ROUND(price*0.9,2),15,0,CURRENT_DATE-INTERVAL 1 DAY,CURRENT_DATE+INTERVAL 2 DAY FROM product_sku WHERE id=25
UNION ALL SELECT -3,id,price,ROUND(price*0.85,2),10,0,CURRENT_DATE+INTERVAL 1 DAY,CURRENT_DATE+INTERVAL 3 DAY FROM product_sku WHERE id=47;
-- Disabled actors are fixtures, never authenticatable staff. The 3 marketing campaigns belong to them.
INSERT INTO `user`(id,username,nickname,password,status) VALUES
(-201,'sample_ops','演示运营','!',1),(-202,'sample_support','演示售后','!',1),(-203,'sample_warehouse','演示仓配','!',1);
INSERT INTO demo_guest(user_id,campaign_id,expires_at) VALUES
(-201,-101,'9999-12-31'),(-202,-102,'9999-12-31'),(-203,-103,'9999-12-31');
INSERT INTO staff_role(user_id,role_code) VALUES(-201,'OPS'),(-202,'SUPPORT'),(-203,'WAREHOUSE');
INSERT INTO operation_log(actor_id,actor,module,action,target) VALUES
(-201,'sample_ops','演示初始化','创建营销样例','首页轮播、优惠券及限时秒杀'),
(-203,'sample_warehouse','演示初始化','创建履约样例','模拟发货与库存流水'),
(-202,'sample_support','演示初始化','创建售后样例','整单退款、拒绝与待审核');
