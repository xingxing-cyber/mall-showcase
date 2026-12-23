package com.yourname.mall.module.benefit.service;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.benefit.mapper.BenefitMapper;
import com.yourname.mall.module.benefit.vo.RewardAccount;
import com.yourname.mall.module.order.dto.OrderCreateDTO;
import com.yourname.mall.module.order.entity.Order;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static java.math.RoundingMode.HALF_UP;

@Service
@RequiredArgsConstructor
public class BenefitService {
    private final BenefitMapper mapper;
    private static final BigDecimal CENT = new BigDecimal("0.01");
    public static final int CHECK_IN = 10;
    public record Tier(String name, int growth, int percent) {}
    public static final List<Tier> TIERS = List.of(new Tier("普通会员",0,100), new Tier("银卡会员",500,95), new Tier("金卡会员",2000,90));
    public static Tier tier(long growth) {
        return TIERS.stream().filter(t -> growth >= t.growth).reduce((a,b) -> b).orElseThrow();
    }
    public static void check(boolean ok, String message) {
        if (!ok) throw BusinessException.of(ResultCode.PARAM_ERROR,message);
    }

    // 账户是同一买家所有积分、成长值变动的串行化点。试算不建账户，不加写锁。
    public RewardAccount account(long user, boolean lock) {
        if (lock) mapper.ensureAccount(user);
        var row = mapper.account(user,lock);
        return row==null ? new RewardAccount(0,0,false) : row;
    }

    private void change(long user, String no, String reason, long points, long growth) {
        if (points==0 && growth==0) return;
        mapper.adjust(points, growth, user);
        mapper.appendLedger(reason, no, points, growth, user);
    }

    @Transactional
    public void checkIn(long user) {
        account(user,true);
        check(mapper.checkIn(user)==1,"今天已签到");
        change(user,null,"每日签到",CHECK_IN,0);
    }

    public record Coupon(long id, String title, BigDecimal saving) {}
    public record Quote(BigDecimal totalAmount, String tier, BigDecimal memberDiscount, List<Coupon> coupons,
                        BigDecimal couponDiscount, long balance, long maxPoints, long pointsUsed,
                        BigDecimal pointsDiscount, BigDecimal freight, BigDecimal payAmount) {}

    private BigDecimal discounted(BigDecimal amount, BigDecimal percent) {
        return amount.multiply(percent).movePointLeft(2).setScale(2,HALF_UP).max(CENT);
    }

    private Quote price(long user, BigDecimal total, OrderCreateDTO dto, BigDecimal freight, boolean lock) {
        check(total.compareTo(CENT)>=0 && total.precision()<=10,"商品金额超出可结算范围");
        var account = account(user,lock);
        Tier tier = tier(account.growth());
        BigDecimal memberPrice = discounted(total,BigDecimal.valueOf(tier.percent));
        Long id = dto.getCouponId();
        List<Coupon> coupons = List.of();
        if (!lock || id!=null) {
            // 停发不影响已领券。下单只锁选中的一张，使用当前读，不依赖事务开始时的快照。
            coupons = mapper.coupons(user,memberPrice,lock ? id : null).stream().map(row -> {
                BigDecimal after = "fixed".equals(row.kind()) ? memberPrice.subtract(row.value()).max(CENT)
                        : discounted(memberPrice,row.value());
                return new Coupon(row.id(),row.title(),memberPrice.subtract(after));
            }).filter(c -> c.saving.signum()>0).toList();
        }
        BigDecimal saving = BigDecimal.ZERO;
        if (id!=null) saving = coupons.stream().filter(c -> c.id==id).findFirst()
                .orElseThrow(() -> BusinessException.of(ResultCode.PARAM_ERROR,"优惠券不可用或未达到会员价门槛")).saving;
        return settle(total,tier,memberPrice,coupons,saving,account.points(),dto.getPoints(),freight);
    }

    // 只计算已核实优惠后的金额，不读取账户、不核销权益。生产结算和离线规则用例共用。
    public static Quote settle(BigDecimal total,Tier tier,BigDecimal memberPrice,List<Coupon> coupons,
                               BigDecimal saving,long balance,Long points,BigDecimal freight) {
        BigDecimal after = memberPrice.subtract(saving);
        // 1 积分抵 1 分钱，最多抵券后金额的 20%，向下取整。
        long max = Math.min(Math.max(0,balance),after.movePointRight(2).longValueExact()/5);
        long used = points==null ? 0 : points;
        check(used>=0 && used<=max,"当前最多可抵扣 "+max+" 积分，请重新确认");
        BigDecimal offset = BigDecimal.valueOf(used,2);
        BigDecimal due = after.subtract(offset).add(freight);
        check(due.compareTo(new BigDecimal("99999999.99"))<=0,"含运费金额超出可结算范围");
        return new Quote(total,tier.name,total.subtract(memberPrice),coupons,saving,balance,max,used,offset,freight,due);
    }

    public Quote preview(long user, BigDecimal total, OrderCreateDTO dto, BigDecimal freight) {
        return price(user,total,dto,freight,false);
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public BigDecimal reserve(long user, String no, BigDecimal total, OrderCreateDTO dto, BigDecimal freight) {
        Quote q = price(user,total,dto,freight,true);
        check(dto.getExpectedPayAmount()==null || dto.getExpectedPayAmount().compareTo(q.payAmount)==0,"应付金额已变化，请重新结算");
        String title = null;
        if (dto.getCouponId()!=null) {
            title = q.coupons.get(0).title;
            check(mapper.reserve(no, user, dto.getCouponId())==1,"该券已使用");
        }
        change(user,no,"下单抵扣",-q.pointsUsed,0);
        mapper.saveSnapshot(
                no, user, q.tier, q.memberDiscount,
                dto.getCouponId(), title, q.couponDiscount, q.pointsUsed);
        return q.payAmount;
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public BigDecimal flashSnapshot(long user,String no,BigDecimal price) {
        // 秒杀不叠加优惠，但收货赠分、退款冲回仍按实付处理。
        mapper.saveSnapshot(no,user,tier(account(user,true).growth()).name(),BigDecimal.ZERO,null,null,BigDecimal.ZERO,0);
        return price;
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public void earn(Order order) {
        long earned = order.getPayAmount().longValue();
        if (earned>0 && mapper.earn(earned, order.getOrderNo())==1) {
            account(order.getUserId(),true);
            change(order.getUserId(),order.getOrderNo(),"确认收货",earned,earned);
        }
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public void reverse(Order order) {
        String no = order.getOrderNo();
        // 无快照的历史订单不参与；已退权益不会再次返还。
        if (mapper.reverse(no)==0) return;
        var row = mapper.lockSnapshot(no);
        long user = order.getUserId();
        account(user,true);
        if (row.get("coupon_id")!=null) check(mapper.releaseCoupon(no, user)==1,"订单用券记录异常");
        change(user,no,"抵扣返还",((Number)row.get("points_used")).longValue(),0);
        long earned = ((Number)row.get("earned")).longValue();
        // 已花掉的赠分也必须冲回，负余额后续自动补足，不允许继续抵扣。
        change(user,no,"退款扣回赠分",-earned,-earned);
    }

    public Map<String,Object> snapshot(String no) {
        return mapper.snapshot(no).stream().findFirst().orElse(Map.of());
    }
}
