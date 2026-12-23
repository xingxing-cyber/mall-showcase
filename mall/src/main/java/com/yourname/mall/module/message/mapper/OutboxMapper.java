package com.yourname.mall.module.message.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.*;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OutboxMapper {
    @Insert("""
        INSERT INTO message_outbox(event_id,business_key,recipient,order_no,kind,title,body)
        VALUES(#{event},#{key},#{recipient},#{orderNo},#{kind},#{title},#{body})
        """)
    void append(String event,String key,long recipient,String orderNo,String kind,String title,String body);

    record Pending(String eventId,int attempts) {}
    @Select("""
        SELECT event_id,attempts FROM message_outbox WHERE next_at<=NOW(3)
        ORDER BY next_at,id LIMIT 32
        """)
    List<Pending> due();

    @Update("""
        UPDATE message_outbox SET state='SENDING',attempts=attempts+1,lease=#{lease},
            next_at=DATE_ADD(NOW(3),INTERVAL 30 SECOND)
        WHERE event_id=#{event} AND next_at<=NOW(3) AND attempts=#{attempts} AND attempts<6
        """)
    int claim(String event,int attempts,String lease);

    @Update("""
        UPDATE message_outbox SET state='SENT',failure=NULL,lease=NULL,next_at=DATE_ADD(NOW(3),INTERVAL 60 SECOND)
        WHERE event_id=#{event} AND lease=#{lease} AND state='SENDING'
        """)
    int confirmed(String event,String lease);

    @Update("""
        UPDATE message_outbox SET state=IF(attempts>=6,'DEAD','RETRY'),failure=#{failure},lease=NULL,
          next_at=IF(attempts>=6,NULL,DATE_ADD(NOW(3),INTERVAL #{delay} SECOND))
        WHERE event_id=#{event} AND lease=#{lease} AND state='SENDING'
        """)
    int failed(String event,String lease,String failure,int delay);

    @Update("""
        UPDATE message_outbox SET state='DEAD',failure='NO_RECEIPT',next_at=NULL,lease=NULL
        WHERE event_id=#{event} AND attempts>=6 AND next_at<=NOW(3)
        """)
    int exhausted(String event);

    // 第一次消费在同一事务内持有事件行锁、插入站内信并完成事件。重投读到 DONE 即返回。
    @Select("SELECT state FROM message_outbox WHERE event_id=#{event} FOR UPDATE")
    String lock(String event);

    @Update("""
        UPDATE message_outbox SET state='DONE',finished=NOW(3),body=NULL,next_at=NULL,lease=NULL,failure=NULL
        WHERE event_id=#{event} AND state<>'DONE'
        """)
    int finish(String event);

    record Entry(long id,String kind,String state,int attempts,int replays,String failure,
                 LocalDateTime created,LocalDateTime nextAt,LocalDateTime finished) {}
    @Select("""
        <script>SELECT id,kind,state,attempts,replays,failure,created,next_at,finished FROM message_outbox
        <if test="state!=null">WHERE state=#{state}</if> ORDER BY id DESC</script>
        """)
    Page<Entry> list(Page<Entry> page,String state);

    record Count(String state,long amount) {}
    @Select("SELECT state,COUNT(*) AS amount FROM message_outbox GROUP BY state")
    List<Count> counts();

    @Update("""
        UPDATE message_outbox SET state='READY',attempts=0,replays=replays+1,next_at=NOW(3),failure=NULL
        WHERE id=#{id} AND state='DEAD' AND replays=#{replays}
        """)
    int replay(long id,int replays);
}
