-- Derive the other tables from the same order facts, never from unrelated random counts.
SET NAMES utf8mb4;
UPDATE `user` u JOIN (SELECT user_id,MIN(create_time) first_order FROM orders WHERE user_id BETWEEN -72 AND -1 GROUP BY user_id) f ON f.user_id=u.id
SET u.create_time=f.first_order-INTERVAL 3 HOUR;
UPDATE user_address a JOIN `user` u ON u.id=a.user_id SET a.create_time=u.create_time+INTERVAL 10 MINUTE WHERE u.id BETWEEN -72 AND -1;
UPDATE user_coupon c JOIN `user` u ON u.id=c.user_id SET c.claimed_at=GREATEST(c.claimed_at,u.create_time+INTERVAL 5 MINUTE) WHERE u.id BETWEEN -72 AND -1;
UPDATE coupon_campaign c JOIN `user` u ON u.id=c.id SET c.starts=u.create_time,c.ends=u.create_time+INTERVAL 7 DAY
WHERE c.id BETWEEN -72 AND -1;
UPDATE user_coupon c JOIN order_benefit b ON b.user_id=c.user_id AND b.coupon_id=c.campaign_id
SET c.order_no=b.order_no WHERE b.reversed=0 AND c.user_id BETWEEN -72 AND -1;
INSERT INTO reward_account(user_id,points,growth)
SELECT u.id,COALESCE(SUM(l.points_delta),0),COALESCE(SUM(l.growth_delta),0) FROM `user` u LEFT JOIN reward_ledger l ON l.user_id=u.id
WHERE u.id BETWEEN -72 AND -1 GROUP BY u.id;
INSERT INTO stock_record(sku_id,order_no,quantity,status,create_time,update_time)
SELECT i.sku_id,o.order_no,i.quantity,IF(o.status IN (4,5),2,1),o.create_time,COALESCE(o.close_time,o.pay_time)
FROM orders o JOIN order_item i ON i.order_id=o.id WHERE o.user_id BETWEEN -72 AND -1;
-- The catalog is an opening balance. Only initialize previously empty sales counters; never deduct live stock.
UPDATE product_spu p JOIN (SELECT i.spu_id,SUM(i.quantity) units FROM order_item i JOIN orders o ON o.id=i.order_id
    WHERE o.user_id BETWEEN -72 AND -1 AND o.status IN (1,2,3,6) GROUP BY i.spu_id) t ON t.spu_id=p.id
SET p.sales=t.units WHERE p.sales=0;
INSERT INTO payment(order_id,order_no,pay_no,amount,status,callback_time,create_time,update_time)
SELECT id,order_no,CONCAT('SIM-',order_no),pay_amount,IF(status=5,3,1),pay_time,pay_time-INTERVAL 1 MINUTE,COALESCE(close_time,pay_time)
FROM orders WHERE user_id BETWEEN -72 AND -1 AND pay_time IS NOT NULL;
INSERT INTO shipment(order_no,carrier,tracking,shipped)
SELECT order_no,ELT(1+MOD(id,3),'星港快递','云山速运','青禾物流'),CONCAT('SIM',order_no),ship_time
FROM orders WHERE user_id BETWEEN -72 AND -1 AND ship_time IS NOT NULL;
INSERT INTO refund_request(order_no,prior_status,amount,reason,decision,reply,reviewer,created,reviewed)
SELECT order_no,IF(receive_time IS NOT NULL,3,IF(ship_time IS NULL,1,2)),pay_amount,
    CASE WHEN status=3 THEN '申请仅退其中一个配件' WHEN ship_time IS NULL THEN '下错规格，想换颜色'
         WHEN receive_time IS NULL THEN '配送期间行程有变，申请退货' ELSE '实物尺寸不合适，已按约定寄回' END,
    CASE status WHEN 6 THEN 0 WHEN 5 THEN 1 ELSE 2 END,
    CASE status WHEN 5 THEN '退回商品已验收入库，原订单实付金额已模拟退还。' WHEN 3 THEN '目前仅支持整单退款，请核对后重新申请。' END,
    IF(status=6,NULL,-202),
    COALESCE(receive_time,ship_time,pay_time)+INTERVAL 20 MINUTE,
    CASE status WHEN 5 THEN close_time WHEN 3 THEN receive_time+INTERVAL 2 HOUR END
FROM orders WHERE user_id BETWEEN -72 AND -1 AND (status IN (5,6) OR (status=3 AND MOD(RIGHT(order_no,3),17)=0)) ORDER BY id;
UPDATE orders o JOIN refund_request r ON r.order_no=o.order_no SET o.update_time=COALESCE(r.reviewed,r.created) WHERE o.user_id BETWEEN -72 AND -1;
INSERT INTO flash_request(sale_id,user_id,state,order_no,next_at,created)
SELECT -1,user_id,'ORDERED',order_no,NULL,create_time FROM orders WHERE user_id BETWEEN -72 AND -1 AND remark='模拟交易 · 限时秒杀';

INSERT INTO shop_message(recipient,kind,title,body,order_no,created)
SELECT o.user_id,'shipment','订单已发货',CONCAT(s.carrier,' · 运单号：',s.tracking),o.order_no,s.shipped
FROM shipment s JOIN orders o ON o.order_no=s.order_no WHERE o.user_id BETWEEN -72 AND -1
UNION ALL SELECT o.user_id,'refund',IF(r.decision=1,'退款申请已通过','退款申请未通过'),r.reply,o.order_no,r.reviewed
FROM refund_request r JOIN orders o ON o.order_no=r.order_no WHERE o.user_id BETWEEN -72 AND -1 AND r.decision<>0;
INSERT INTO message_read(user_id,message_id,read_at)
SELECT recipient,id,created+INTERVAL 8 MINUTE FROM shop_message WHERE recipient BETWEEN -72 AND -1 AND MOD(id,4)<>0;
-- Already delivered to the local inbox. Never enqueue work or publish to RabbitMQ.
INSERT INTO message_outbox(event_id,business_key,recipient,order_no,kind,title,body,state,next_at,created,finished)
SELECT UUID(),CONCAT('sample:',kind,':',order_no),recipient,order_no,kind,title,body,'DONE',NULL,created,created
FROM shop_message WHERE recipient BETWEEN -72 AND -1;

INSERT INTO review(user_id,order_id,order_item_id,spu_id,sku_id,rating,content,images,create_time)
SELECT user_id,order_id,item_id,spu_id,sku_id,CASE rn WHEN 2 THEN IF(MOD(spu_id,4)=0,5,4) WHEN 3 THEN IF(MOD(spu_id,3)=0,4,3) ELSE 5 END,
    CASE rn WHEN 1 THEN ELT(spu_id,'屏幕看小字很清晰，户外也好读。','地铁上开降噪，能听清播客了。','背着通勤不累，开会也不用找插座。',
    '单手回消息正合适。','横屏看剧时能听出左右声道。','分屏一边看资料一边记笔记很方便。','合照终于能把大家都拍进去了。',
    '雾面屏在靠窗的位置反光少。','相机的 SD 卡可以直接读，省了转接器。','网课用的摄像头有遮挡盖，用完顺手一推。',
    '数字键盘做表格很顺手。','不塞耳道，戴眼镜也很轻松。','包耳垫挺软，接线听歌也方便。','跑步时耳挂很稳，出汗也没滑。',
    '电脑和手机之间切换很快。','长焦拍舞台比数码裁剪清楚。','横屏时肩键的位置正好。','出差能顺手给耳机盒补电。',
    '高刷屏打游戏很流畅。','翻过来做演示很方便。','独立数字键盘录账快了不少。','在路边接电话，对方听得清。',
    '接收器插上就能用，麦克风可以拆。','露营带出门很轻便。')
    WHEN 2 THEN CONCAT(sku_name,' 和页面配图接近，',ELT(1+MOD(spu_id,3),'包装保护得不错。','说明书可以再详细点。','发货比预计快。'))
    WHEN 4 THEN CONCAT('帮家人挑的',sku_name,'，',ELT(1+MOD(spu_id,3),'到手就用上了。','装进通勤包大小正好。','比想象中好上手。'))
    ELSE CONCAT(ELT(1+MOD(spu_id,3),'希望增加更轻的版本','包装盒有点压痕','第一次设置花了点时间'),'，',sku_name,' 实物符合预期。') END,
    JSON_ARRAY(),receive_time+INTERVAL 6 HOUR
FROM (SELECT o.user_id,i.order_id,i.id item_id,i.spu_id,i.sku_id,i.sku_name,o.receive_time,
    ROW_NUMBER() OVER(PARTITION BY i.spu_id ORDER BY o.receive_time DESC,i.id) rn
    FROM order_item i JOIN orders o ON i.order_id=o.id WHERE o.user_id BETWEEN -72 AND -1 AND o.status=3) ranked
WHERE rn<=2+MOD(spu_id,3) ORDER BY receive_time;
INSERT INTO review_management(review_id,reply,replied_at)
SELECT id,CASE WHEN rating=5 THEN '感谢分享实际使用感受，祝使用愉快！' WHEN MOD(spu_id,3)=0 THEN '已记录您对重量的建议，感谢反馈。'
    WHEN MOD(spu_id,3)=1 THEN '抱歉包装有压痕，请检查商品，如有损坏可联系我们。' ELSE '感谢建议，我们会补充首次设置说明。' END,
    create_time+INTERVAL 2 HOUR FROM review WHERE user_id BETWEEN -72 AND -1 AND rating<>4;
