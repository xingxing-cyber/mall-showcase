package com.yourname.mall.module.flash.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yourname.mall.module.flash.vo.FlashCard;
import org.apache.ibatis.annotations.*;
import java.math.BigDecimal;
import java.util.List;

@Mapper
public interface FlashMapper {
    record Spec(BigDecimal price,int stock) {}
    record Balance(long revision,int remaining) {}
    record Job(long id,long saleId,long userId,int attempts,int generation) {}
    record Command(long skuId,BigDecimal listPrice,BigDecimal price,String receiverInfo,int enabled) {}
    record Outcome(String state,String orderNo,String failure) {}

    @Select("""
        SELECT s.price,s.stock FROM product_sku s JOIN product_spu p ON p.id=s.spu_id
        JOIN category c ON c.id=p.category_id
        WHERE s.id=#{sku} AND s.deleted=0 AND p.deleted=0 AND p.status=1 AND c.deleted=0 FOR SHARE
        """)
    Spec spec(long sku);

    @Insert("""
        INSERT INTO flash_sale(sku_id,list_price,price,quota,starts,ends)
        VALUES(#{sku},#{listPrice},#{price},#{quota},FROM_UNIXTIME(#{start}),FROM_UNIXTIME(#{end}))
        """)
    void create(long sku,BigDecimal listPrice,BigDecimal price,int quota,long start,long end);

    @Select("SELECT LAST_INSERT_ID()")
    long createdId();

    @Update("UPDATE flash_sale SET stopped=1 WHERE id=#{sale} AND stopped=0 AND ends>NOW()")
    int stop(long sale);

    @Select("""
        <script>
        SELECT f.id,f.sku_id,s.spu_id,p.name,s.sku_name,COALESCE(NULLIF(s.image,''),p.main_image) image,
               f.list_price,f.price,f.quota,f.quota-f.held remaining,
               UNIX_TIMESTAMP(f.starts)*1000 starts_at,UNIX_TIMESTAMP(f.ends)*1000 ends_at,f.stopped,
               (s.stock>0 AND s.price=f.list_price AND s.deleted=0 AND p.status=1 AND p.deleted=0 AND c.deleted=0) available,
               r.state,r.order_no,r.failure,
               <choose><when test="admin">
               (SELECT COUNT(*) FROM flash_request q WHERE q.sale_id=f.id AND q.state='QUEUED') queued,
               (SELECT COUNT(*) FROM flash_request q WHERE q.sale_id=f.id AND q.state='FAILED') failed
               </when><otherwise>NULL queued,NULL failed</otherwise></choose>
        FROM flash_sale f JOIN product_sku s ON s.id=f.sku_id JOIN product_spu p ON p.id=s.spu_id
        JOIN category c ON c.id=p.category_id
        LEFT JOIN flash_request r ON r.sale_id=f.id AND r.user_id=#{user}
        <if test="!admin">WHERE (f.stopped=0 AND f.ends>NOW() AND s.deleted=0 AND p.status=1 AND p.deleted=0 AND c.deleted=0) OR r.id IS NOT NULL</if>
        ORDER BY IF(r.state='QUEUED',1,0) DESC,(f.stopped=0 AND f.ends>NOW()) DESC,(f.starts &lt;= NOW()) DESC,f.id DESC
        </script>
        """)
    Page<FlashCard> cards(Page<FlashCard> page,long user,boolean admin);

    @Select("SELECT revision,quota-held remaining FROM flash_sale WHERE id=#{sale}")
    Balance balance(long sale);

    @Update("""
        UPDATE flash_sale SET held=held+1,revision=revision+1
        WHERE id=#{sale} AND held<quota AND stopped=0 AND starts<=NOW() AND ends>NOW() AND price=#{expected}
        """)
    int hold(long sale,BigDecimal expected);

    @Update("UPDATE flash_sale SET held=held-1,revision=revision+1 WHERE id=#{sale} AND held>0")
    int release(long sale);

    @Select("SELECT state,order_no,failure FROM flash_request WHERE sale_id=#{sale} AND user_id=#{user}")
    Outcome result(long sale,long user);

    @Insert("INSERT INTO flash_request(sale_id,user_id,receiver_info) VALUES(#{sale},#{user},#{receiver})")
    void enqueue(long sale,long user,String receiver);

    @Update("""
        UPDATE flash_request SET state='QUEUED',receiver_info=#{receiver},failure=NULL,generation=generation+1,attempts=0,next_at=NOW(3),created=NOW(3)
        WHERE sale_id=#{sale} AND user_id=#{user} AND state='FAILED'
        """)
    int requeue(long sale,long user,String receiver);

    @Select("SELECT id,sale_id,user_id,attempts,generation FROM flash_request WHERE state='QUEUED' AND next_at<=NOW(3) ORDER BY next_at,id LIMIT 32")
    List<Job> due();

    @Select("SELECT id FROM flash_request WHERE id=#{id} AND generation=#{generation} AND attempts=#{attempts} AND state='QUEUED' AND next_at<=NOW(3) FOR UPDATE SKIP LOCKED")
    Long lock(Job job);

    @Select("""
        SELECT f.sku_id,f.list_price,f.price,r.receiver_info,(u.status=0 AND u.deleted=0) enabled
        FROM flash_request r JOIN flash_sale f ON r.sale_id=f.id JOIN `user` u ON u.id=r.user_id WHERE r.id=#{id}
        """)
    Command command(long id);

    @Update("""
        UPDATE flash_request SET state='ORDERED',order_no=#{no},receiver_info=NULL,next_at=NULL
        WHERE id=#{id} AND state='QUEUED'
        """)
    int complete(long id,String no);

    @Update("""
        UPDATE flash_request SET next_at=TIMESTAMPADD(SECOND,#{seconds},NOW(3)),attempts=attempts+1
        WHERE id=#{job.id} AND state='QUEUED' AND attempts=#{job.attempts} AND generation=#{job.generation}
        """)
    int defer(Job job,int seconds);

    @Update("""
        UPDATE flash_request SET state='FAILED',failure=#{reason},receiver_info=NULL,next_at=NULL
        WHERE id=#{job.id} AND state='QUEUED' AND attempts=#{job.attempts} AND generation=#{job.generation}
        """)
    int fail(Job job,String reason);

    @Select("SELECT sale_id FROM flash_request WHERE order_no=#{no} AND state='ORDERED'")
    Long saleForOrder(String no);

    @Update("UPDATE flash_request SET state='RELEASED' WHERE order_no=#{no} AND state='ORDERED'")
    int close(String no);
}
