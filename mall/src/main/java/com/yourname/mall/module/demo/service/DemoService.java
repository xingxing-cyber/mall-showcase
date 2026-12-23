package com.yourname.mall.module.demo.service;

import com.yourname.mall.common.util.JwtUtil;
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
        demo.campaign();
        long campaign=coupons.lastId();
        demo.tag(uid,campaign);
        coupons.grant(uid,campaign);
        demo.address(uid);
        demo.cart(uid);
        // 已发货快照仅用于查询，不能进入下单、扣库存或支付流程。
        String no="99"+String.format(java.util.Locale.ROOT,"%017d",uid);
        if (demo.order(uid,no)!=1 || demo.item(no)!=1) throw new IllegalStateException("缺少演示商品");
        demo.ship(no);
        return Map.of("token",jwt.generate(uid,user.getUsername(),"DEMO",0,3600),"user",accounts.getById(uid));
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
