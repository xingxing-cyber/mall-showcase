package com.yourname.mall.module.order.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.order.dto.OrderCreateDTO;
import com.yourname.mall.module.order.service.AfterSaleService;
import com.yourname.mall.module.order.service.OrderService;
import com.yourname.mall.module.order.service.OrderViewService;
import com.yourname.mall.module.order.vo.OrderVO;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "订单")
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final OrderViewService views;
    private final AfterSaleService afterSale;

    public record Application(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=300) String reason) {}

    @PostMapping("/{orderNo}/refund")
    public Result<Void> apply(@PathVariable String orderNo,@Valid @RequestBody Application input) {
        afterSale.apply(UserContext.requireUserId(),orderNo,input.reason());
        return Result.success();
    }

    @PostMapping("/quote")
    public Result<?> quote(@RequestBody OrderCreateDTO dto) {
        return Result.success(orderService.quote(UserContext.requireUserId(),dto));
    }

    @Operation(summary = "创建订单", description = "从购物车或立即购买")
    @PostMapping
    public Result<OrderVO> create(@RequestBody @Valid OrderCreateDTO dto) {
        return Result.success(views.create(UserContext.requireUserId(),dto));
    }

    @Operation(summary = "我的订单", description = "可按状态筛选")
    @GetMapping
    public Result<List<OrderVO>> list(@RequestParam(required = false) Integer status) {
        return Result.success(views.list(UserContext.requireUserId(),status));
    }

    @Operation(summary = "订单详情")
    @GetMapping("/{orderNo}")
    public Result<OrderVO> detail(@PathVariable String orderNo) {
        return Result.success(views.detail(UserContext.requireUserId(),orderNo));
    }

    @Operation(summary = "取消订单")
    @PutMapping("/{orderNo}/cancel")
    public Result<Void> cancel(@PathVariable String orderNo) {
        orderService.cancel(UserContext.requireUserId(), orderNo);
        return Result.success();
    }

    @Operation(summary = "确认收货")
    @PutMapping("/{orderNo}/receive")
    public Result<Void> receive(@PathVariable String orderNo) {
        orderService.receive(UserContext.requireUserId(), orderNo);
        return Result.success();
    }
}
