package com.yourname.mall.module.agent.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.Result;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.agent.service.CartPlanService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai/cart-plans")
@RequiredArgsConstructor
public class CartPlanController {
    private final CartPlanService service;

    @GetMapping("/{id}")
    public Result<?> get(@PathVariable long id) {
        return Result.success(service.get(UserContext.requireUserId(),id));
    }

    @PostMapping("/{id}/{decision:confirm|decline}")
    public Result<?> decide(@PathVariable long id, @PathVariable String decision,
                            @RequestBody(required=false) JsonNode body) {
        if (body!=null && (!body.isObject() || !body.isEmpty()))
            throw BusinessException.of(ResultCode.PARAM_ERROR,"确认清单时不能修改商品或数量");
        return Result.success(service.decide(UserContext.requireUserId(),id,"confirm".equals(decision)));
    }
}
