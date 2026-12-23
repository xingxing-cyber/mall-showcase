package com.yourname.mall.module.flash.service;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.flash.mapper.FlashMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import java.util.List;

/** 有界预扣：可抢 = 已提交余量 - 正在受理的租约数。每个活动只用一个 key。 */
@Service
@Slf4j
@RequiredArgsConstructor
public class FlashGate {
    private final StringRedisTemplate redis;
    private final FlashMapper mapper;
    private static final DefaultRedisScript<Long> TAKE = new DefaultRedisScript<>("""
        local k = KEYS[1]
        if redis.call('exists',k)==0 then
          if not ARGV[3] then return -1 end
          redis.call('hmset',k,'rev',ARGV[3],'left',ARGV[4])
          redis.call('expire',k,30)
        end
        if redis.call('hexists',k,ARGV[1])==1 then return 2 end
        if redis.call('hlen',k)-2 >= tonumber(redis.call('hget',k,'left')) then return 0 end
        redis.call('hset',k,ARGV[1],ARGV[2])
        return 1
        """,Long.class);
    // 事务回调可能乱序。旧版本不能覆盖新余量，旧租约也不能误删新尝试。
    private static final DefaultRedisScript<Long> SYNC = new DefaultRedisScript<>("""
        local k = KEYS[1]
        local rev = redis.call('hget',k,'rev')
        if not rev then return 0 end
        if tonumber(ARGV[3]) > tonumber(rev) then
          redis.call('hmset',k,'rev',ARGV[3],'left',ARGV[4])
        end
        if redis.call('hget',k,ARGV[1])==ARGV[2] then redis.call('hdel',k,ARGV[1]) end
        return 1
        """,Long.class);

    private List<String> key(long sale) { return List.of("mall:flash:"+sale); }

    /** -1 需要冷启动，0 暂无余量，1 预扣成功，2 同一买家正在提交。 */
    public long take(long sale,long user,String token) {
        String field="u:"+user;
        try {
            long code=redis.execute(TAKE,key(sale),field,token);
            if (code!=-1) return code;
            var b=mapper.balance(sale);
            if (b==null) throw BusinessException.of(ResultCode.NOT_FOUND,"活动不存在");
            return redis.execute(TAKE,key(sale),field,token,Long.toString(b.revision()),Integer.toString(b.remaining()));
        } catch (DataAccessException ex) {
            throw BusinessException.of(ResultCode.FAIL,"抢购服务暂不可用，请稍后再试");
        }
    }

    public void sync(long sale,long user,String token,FlashMapper.Balance b) {
        try {
            redis.execute(SYNC,key(sale),"u:"+user,token,Long.toString(b==null ? -1 : b.revision()),
                    Integer.toString(b==null ? 0 : b.remaining()));
        } catch (RuntimeException ex) {
            // 不延长 key 有效期，进程中断或回写失败后最多 30 秒按 MySQL 重新初始化。
            log.warn("秒杀活动 #{} 余量同步失败，等待缓存重建",sale);
        }
    }
}
