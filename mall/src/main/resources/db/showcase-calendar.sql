-- Bounded rolling fixture. Shift only our reserved rows, including dependent timestamps, by full days.
SET @days=(SELECT DATEDIFF(CURRENT_DATE,MAX(pay_time)) FROM orders WHERE user_id BETWEEN -72 AND -1);
UPDATE `user` SET create_time=create_time+INTERVAL @days DAY WHERE id BETWEEN -72 AND -1;
UPDATE user_address SET create_time=create_time+INTERVAL @days DAY WHERE user_id BETWEEN -72 AND -1;
UPDATE user_coupon SET claimed_at=claimed_at+INTERVAL @days DAY WHERE user_id BETWEEN -72 AND -1;
UPDATE coupon_campaign SET starts=starts+INTERVAL @days DAY, ends=ends+INTERVAL @days DAY WHERE id BETWEEN -72 AND -1 OR id IN (-101,-102,-103);
UPDATE flash_sale SET starts=starts+INTERVAL @days DAY, ends=ends+INTERVAL @days DAY WHERE id IN (-1,-2,-3);
UPDATE flash_request SET created=created+INTERVAL @days DAY WHERE sale_id=-1 AND user_id BETWEEN -72 AND -1;
UPDATE orders SET create_time=create_time+INTERVAL @days DAY,expire_time=expire_time+INTERVAL @days DAY,
    pay_time=pay_time+INTERVAL @days DAY,ship_time=ship_time+INTERVAL @days DAY,receive_time=receive_time+INTERVAL @days DAY,
    close_time=close_time+INTERVAL @days DAY,update_time=update_time+INTERVAL @days DAY WHERE user_id BETWEEN -72 AND -1;
UPDATE order_item i JOIN orders o ON o.id=i.order_id SET i.create_time=o.create_time WHERE o.user_id BETWEEN -72 AND -1;
UPDATE stock_record s JOIN orders o ON o.order_no=s.order_no SET s.create_time=o.create_time,s.update_time=COALESCE(o.close_time,o.pay_time)
WHERE o.user_id BETWEEN -72 AND -1;
UPDATE payment p JOIN orders o ON o.id=p.order_id SET p.create_time=o.pay_time-INTERVAL 1 MINUTE,p.callback_time=o.pay_time,
    p.update_time=COALESCE(o.close_time,o.pay_time) WHERE o.user_id BETWEEN -72 AND -1;
UPDATE shipment s JOIN orders o ON o.order_no=s.order_no SET s.shipped=o.ship_time WHERE o.user_id BETWEEN -72 AND -1;
UPDATE refund_request r JOIN orders o ON o.order_no=r.order_no SET r.created=r.created+INTERVAL @days DAY,r.reviewed=r.reviewed+INTERVAL @days DAY
WHERE o.user_id BETWEEN -72 AND -1;
UPDATE review SET create_time=create_time+INTERVAL @days DAY WHERE user_id BETWEEN -72 AND -1;
UPDATE review_management m JOIN review r ON r.id=m.review_id SET m.replied_at=m.replied_at+INTERVAL @days DAY WHERE r.user_id BETWEEN -72 AND -1;
UPDATE reward_ledger SET created=created+INTERVAL @days DAY WHERE user_id BETWEEN -72 AND -1;
UPDATE shop_message SET created=created+INTERVAL @days DAY WHERE recipient BETWEEN -72 AND -1;
UPDATE message_read SET read_at=read_at+INTERVAL @days DAY WHERE user_id BETWEEN -72 AND -1;
UPDATE message_outbox SET created=created+INTERVAL @days DAY,finished=finished+INTERVAL @days DAY WHERE recipient BETWEEN -72 AND -1;
SET @days=NULL;
