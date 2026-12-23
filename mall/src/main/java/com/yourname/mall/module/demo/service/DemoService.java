package com.yourname.mall.module.demo.service;

import com.yourname.mall.common.util.JwtUtil;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.admin.service.AdminUserService;
import com.yourname.mall.module.benefit.service.RewardService;
import com.yourname.mall.module.order.service.OrderService;
import com.yourname.mall.module.order.service.OrderViewService;
import com.yourname.mall.module.agent.service.ToolRegistry;
import com.yourname.mall.module.benefit.mapper.CouponMapper;
import com.yourname.mall.module.demo.mapper.DemoMapper;
import com.yourname.mall.module.user.entity.User;
import com.yourname.mall.module.user.mapper.UserMapper;
import com.yourname.mall.module.user.service.UserService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.yourname.mall.module.agent.dto.ToolCall;
import com.yourname.mall.module.agent.vo.AgentCenter.Tool;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DemoService {
    private final DemoMapper demo;
    private final OrderService orders;
    private final OrderViewService views;
    private final AdminUserService buyers;
    private final RewardService rewards;
    private final UserMapper users;
    private final UserService accounts;
    private final CouponMapper coupons;
    private final JwtUtil jwt;
    private final ToolRegistry tools;
    @Value("${mall.demo.enabled:false}") private boolean enabled;

    @PostConstruct void verifyDatabase() {
        if (enabled && demo.hasRegularUsers()) {
            throw new IllegalStateException("访客演示必须使用独立数据库，当前库包含非演示用户");
        }
    }

    public boolean enabled() { return enabled; }

    @Transactional
    public Map<String,Object> guest() {
        var user = new User();
        user.setUsername("guest_"+UUID.randomUUID());
        user.setPassword("!"); // 无密码登录入口，非 BCrypt 值不能用于普通登录
        user.setNickname("演示用户");
        user.setStatus(0);
        users.insert(user);
        long uid=user.getId();
        demo.signIn(user.getUsername());
        demo.campaign();
        long campaign=coupons.lastId();
        demo.tag(uid,campaign);
        coupons.grant(uid,campaign);
        demo.address(uid);
        demo.cart(uid);
        // Only historical snapshots: the visitor's new orders still use the normal checkout transaction.
        if (demo.examples(uid)!=4 || demo.exampleItems(uid)!=4) throw new IllegalStateException("缺少演示商品");
        demo.payments(uid);
        demo.stock(uid);
        demo.ship(uid);
        demo.afterSales(uid);
        demo.benefits(uid);
        demo.earned(uid);
        demo.account(uid);
        demo.notifications(uid);
        demo.reads(uid);
        demo.preferences(uid);
        return Map.of("token",jwt.generate(uid,user.getUsername(),"DEMO",0,3600),"user",accounts.getById(uid));
    }

    // Admin-only showcase projections. Buyer APIs and local AI order lookup remain owner-only.
    @Transactional(readOnly=true)
    public Map<String,Object> detail(String no) {
        Long owner=demo.visibleOwner(UserContext.requireUserId(),no);
        if (owner==null) throw BusinessException.of(ResultCode.NOT_FOUND,"订单不存在");
        var order=views.detail(owner,no);
        var fulfillment=new java.util.HashMap<>(order.getFulfillment());
        fulfillment.put("payment",demo.payment(no));
        return Map.of("items",order.getItems(),"fulfillment",fulfillment);
    }

    public Map<String,Object> exampleRun() {
        return demo.exampleRun();
    }

    private void requireVisible(long id) {
        if (id!=UserContext.requireUserId() && demo.sample(id)==0)
            throw BusinessException.of(ResultCode.NOT_FOUND,"买家不存在");
    }

    public List<Map<String,Object>> transactions(long id) {
        requireVisible(id);
        return buyers.orders(id);
    }

    public Map<String,Object> ledger(long id,int pageNo) {
        requireVisible(id);
        return rewards.member(id,pageNo);
    }

    // 只承认明确审查过的只读工具，新注册的工具不自动对外开放。
    private static final List<String> TOOLS=List.of("searchProducts","getProductDetail","checkStock",
            "compareProducts","getAvailableCoupons","calculateOrderPrice");

    public List<Tool> catalog() {
        return tools.catalog().stream().filter(t -> TOOLS.contains(t.key())).toList();
    }

    public ToolRegistry.Outcome test(long uid,ToolCall call) {
        return tools.run(uid,TOOLS,call);
    }

    // 令牌到期后再留出在途请求的时间；多个实例只处理自己锁定的行。
    @Scheduled(fixedDelayString="${mall.demo.cleanup-ms:30000}")
    @Transactional
    public void cleanup() {
        if (!enabled) return;
        for (var row : demo.expired()) {
            long id=row.userId();
            // Reuse the normal idempotent release before deleting any stock or benefit records.
            for (String no:demo.pending(id)) orders.cancel(id,no);
            demo.removeSignIn(id);
            demo.removeLedger(id);
            demo.removeRewards(id);
            demo.removeBenefits(id);
            demo.removeReads(id);
            demo.removeInbox(id);
            demo.removeRefunds(id);
            demo.removePayments(id);
            demo.removeStock(id);
            demo.messages(id);
            demo.sessions(id);
            demo.shipments(id);
            demo.items(id);
            demo.orders(id);
            demo.carts(id);
            demo.addresses(id);
            demo.marks(id);
            demo.coupons(id);
            demo.untag(id);
            demo.removeCampaign(row.campaignId());
            demo.removeUser(id);
        }
    }
}
