-- 只读：在独立演示库执行，输出数量和对账结果，不输出凭据、地址、对话或用户明细。
SET NAMES utf8mb4;
SELECT COUNT(*) AS sample_buyers FROM demo_guest WHERE user_id BETWEEN -72 AND -1 AND campaign_id=user_id;
SELECT COUNT(*) AS sample_orders,COUNT(DISTINCT DATE(pay_time)) AS paid_days,
       SUM(status IN (1,2,3,6)) AS paid_orders,SUM(status=5) AS refunded,SUM(status=6) AS pending_refunds,
       SUM(IF(status IN (1,2,3,6),pay_amount,0)) AS net_revenue
FROM orders WHERE user_id BETWEEN -72 AND -1;
SELECT COUNT(*) AS items,COUNT(DISTINCT i.sku_id) AS variants,COUNT(DISTINCT i.spu_id) AS products
FROM order_item i JOIN orders o ON o.id=i.order_id WHERE o.user_id BETWEEN -72 AND -1;
SELECT COUNT(*) AS payment_mismatches FROM orders o
LEFT JOIN order_benefit b ON b.order_no=o.order_no
LEFT JOIN payment p ON p.order_id=o.id
WHERE o.user_id BETWEEN -72 AND -1 AND (b.order_no IS NULL OR o.total_amount<>(SELECT SUM(total_price) FROM order_item WHERE order_id=o.id)
   OR o.pay_amount<>o.total_amount+o.freight-b.member_discount-b.coupon_discount-b.points_used/100
   OR (o.pay_time IS NULL)<>(p.id IS NULL) OR p.amount<>o.pay_amount OR p.status<>IF(o.status=5,3,1));
SELECT COUNT(*) AS reward_mismatches FROM reward_account a WHERE a.user_id BETWEEN -72 AND -1 AND
   (a.points<>(SELECT COALESCE(SUM(points_delta),0) FROM reward_ledger l WHERE l.user_id=a.user_id)
    OR a.growth<>(SELECT COALESCE(SUM(growth_delta),0) FROM reward_ledger l WHERE l.user_id=a.user_id));
SELECT COUNT(*) AS pending_jobs FROM (
    SELECT id FROM message_outbox WHERE recipient BETWEEN -72 AND -1 AND state<>'DONE'
    UNION ALL SELECT id FROM flash_request WHERE user_id BETWEEN -72 AND -1 AND state='QUEUED'
) jobs;

-- Exact counts, not the estimates from information_schema. Only the known application tables.
SELECT * FROM (
SELECT 'account_version' AS table_name, COUNT(*) AS row_count FROM `account_version`
    UNION ALL SELECT 'ai_agent' AS table_name, COUNT(*) AS row_count FROM `ai_agent`
    UNION ALL SELECT 'ai_agent_execution' AS table_name, COUNT(*) AS row_count FROM `ai_agent_execution`
    UNION ALL SELECT 'ai_agent_store' AS table_name, COUNT(*) AS row_count FROM `ai_agent_store`
    UNION ALL SELECT 'ai_agent_trace' AS table_name, COUNT(*) AS row_count FROM `ai_agent_trace`
    UNION ALL SELECT 'ai_agent_version' AS table_name, COUNT(*) AS row_count FROM `ai_agent_version`
    UNION ALL SELECT 'ai_cart_plan' AS table_name, COUNT(*) AS row_count FROM `ai_cart_plan`
    UNION ALL SELECT 'ai_chat_card' AS table_name, COUNT(*) AS row_count FROM `ai_chat_card`
    UNION ALL SELECT 'ai_chat_feedback' AS table_name, COUNT(*) AS row_count FROM `ai_chat_feedback`
    UNION ALL SELECT 'ai_chat_message' AS table_name, COUNT(*) AS row_count FROM `ai_chat_message`
    UNION ALL SELECT 'ai_chat_session' AS table_name, COUNT(*) AS row_count FROM `ai_chat_session`
    UNION ALL SELECT 'ai_chat_source' AS table_name, COUNT(*) AS row_count FROM `ai_chat_source`
    UNION ALL SELECT 'ai_invocation' AS table_name, COUNT(*) AS row_count FROM `ai_invocation`
    UNION ALL SELECT 'ai_prompt' AS table_name, COUNT(*) AS row_count FROM `ai_prompt`
    UNION ALL SELECT 'ai_rag_config' AS table_name, COUNT(*) AS row_count FROM `ai_rag_config`
    UNION ALL SELECT 'ai_rag_log' AS table_name, COUNT(*) AS row_count FROM `ai_rag_log`
    UNION ALL SELECT 'ai_routing' AS table_name, COUNT(*) AS row_count FROM `ai_routing`
    UNION ALL SELECT 'ai_settings' AS table_name, COUNT(*) AS row_count FROM `ai_settings`
    UNION ALL SELECT 'cart' AS table_name, COUNT(*) AS row_count FROM `cart`
    UNION ALL SELECT 'category' AS table_name, COUNT(*) AS row_count FROM `category`
    UNION ALL SELECT 'coupon_campaign' AS table_name, COUNT(*) AS row_count FROM `coupon_campaign`
    UNION ALL SELECT 'demo_guest' AS table_name, COUNT(*) AS row_count FROM `demo_guest`
    UNION ALL SELECT 'flash_request' AS table_name, COUNT(*) AS row_count FROM `flash_request`
    UNION ALL SELECT 'flash_sale' AS table_name, COUNT(*) AS row_count FROM `flash_sale`
    UNION ALL SELECT 'home_banner' AS table_name, COUNT(*) AS row_count FROM `home_banner`
    UNION ALL SELECT 'knowledge_base' AS table_name, COUNT(*) AS row_count FROM `knowledge_base`
    UNION ALL SELECT 'knowledge_chunk' AS table_name, COUNT(*) AS row_count FROM `knowledge_chunk`
    UNION ALL SELECT 'knowledge_document' AS table_name, COUNT(*) AS row_count FROM `knowledge_document`
    UNION ALL SELECT 'knowledge_index' AS table_name, COUNT(*) AS row_count FROM `knowledge_index`
    UNION ALL SELECT 'knowledge_vector' AS table_name, COUNT(*) AS row_count FROM `knowledge_vector`
    UNION ALL SELECT 'login_event' AS table_name, COUNT(*) AS row_count FROM `login_event`
    UNION ALL SELECT 'message_outbox' AS table_name, COUNT(*) AS row_count FROM `message_outbox`
    UNION ALL SELECT 'message_read' AS table_name, COUNT(*) AS row_count FROM `message_read`
    UNION ALL SELECT 'operation_log' AS table_name, COUNT(*) AS row_count FROM `operation_log`
    UNION ALL SELECT 'order_benefit' AS table_name, COUNT(*) AS row_count FROM `order_benefit`
    UNION ALL SELECT 'order_item' AS table_name, COUNT(*) AS row_count FROM `order_item`
    UNION ALL SELECT 'orders' AS table_name, COUNT(*) AS row_count FROM `orders`
    UNION ALL SELECT 'payment' AS table_name, COUNT(*) AS row_count FROM `payment`
    UNION ALL SELECT 'product_mark' AS table_name, COUNT(*) AS row_count FROM `product_mark`
    UNION ALL SELECT 'product_sku' AS table_name, COUNT(*) AS row_count FROM `product_sku`
    UNION ALL SELECT 'product_spu' AS table_name, COUNT(*) AS row_count FROM `product_spu`
    UNION ALL SELECT 'refund_request' AS table_name, COUNT(*) AS row_count FROM `refund_request`
    UNION ALL SELECT 'review' AS table_name, COUNT(*) AS row_count FROM `review`
    UNION ALL SELECT 'review_management' AS table_name, COUNT(*) AS row_count FROM `review_management`
    UNION ALL SELECT 'reward_account' AS table_name, COUNT(*) AS row_count FROM `reward_account`
    UNION ALL SELECT 'reward_ledger' AS table_name, COUNT(*) AS row_count FROM `reward_ledger`
    UNION ALL SELECT 'shipment' AS table_name, COUNT(*) AS row_count FROM `shipment`
    UNION ALL SELECT 'shop_image' AS table_name, COUNT(*) AS row_count FROM `shop_image`
    UNION ALL SELECT 'shop_message' AS table_name, COUNT(*) AS row_count FROM `shop_message`
    UNION ALL SELECT 'shop_settings' AS table_name, COUNT(*) AS row_count FROM `shop_settings`
    UNION ALL SELECT 'staff_role' AS table_name, COUNT(*) AS row_count FROM `staff_role`
    UNION ALL SELECT 'stock_record' AS table_name, COUNT(*) AS row_count FROM `stock_record`
    UNION ALL SELECT 'user' AS table_name, COUNT(*) AS row_count FROM `user`
    UNION ALL SELECT 'user_address' AS table_name, COUNT(*) AS row_count FROM `user_address`
    UNION ALL SELECT 'user_coupon' AS table_name, COUNT(*) AS row_count FROM `user_coupon`
) counts ORDER BY row_count=0 DESC,table_name;
