package com.yourname.mall.module.admin.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.admin.ExcelExport;
import com.yourname.mall.module.order.service.AdminOrderService;
import com.yourname.mall.module.order.service.AdminOrderService.Filters;
import com.yourname.mall.module.order.service.AfterSaleService;
import com.yourname.mall.module.order.service.OrderService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台订单管理。
 *
 * SecurityConfig 分别授权客服和仓库操作，导出仅限超级管理员。
 */
@Tag(name = "后台-订单管理")
@RestController
@RequestMapping("/api/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {

    private final AdminOrderService adminOrderService;
    private final OrderService orders;
    private final AfterSaleService afterSale;

    @Operation(summary = "订单列表")
    @GetMapping
    public Result<?> list(@Valid Filters filters, @RequestParam(defaultValue="1") int pageNo) {
        return Result.success(adminOrderService.orders(filters,pageNo));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@Valid Filters filters) {
        var rows = adminOrderService.export(filters);
        return ExcelExport.file("订单",rows,"订单号","orderNo","下单时间","createTime","订单金额（元）","payAmount","状态","statusName");
    }

    @GetMapping("/pending-counts")
    public Result<?> pendingCounts(jakarta.servlet.http.HttpServletRequest request) {
        var counts = adminOrderService.pendingCounts();
        if (!request.isUserInRole("ADMIN")) {
            if (!request.isUserInRole("SUPPORT")) counts.remove("refunds");
            if (!request.isUserInRole("WAREHOUSE")) counts.remove("shipments");
        }
        return Result.success(counts);
    }

    @GetMapping("/shipments")
    public Result<?> shipments(@RequestParam(defaultValue="") String keyword,
                               @RequestParam(defaultValue="-1") int state,
                               @RequestParam(defaultValue="1") int pageNo) {
        return Result.success(adminOrderService.shipments(keyword,state,pageNo));
    }

    @GetMapping("/refunds")
    public Result<?> refunds(@RequestParam(defaultValue="") String keyword,
                             @RequestParam(defaultValue="-1") int state,
                             @RequestParam(defaultValue="1") int pageNo) {
        return Result.success(adminOrderService.refunds(keyword,state,pageNo));
    }

    @GetMapping("/{id}/items")
    public Result<?> items(@PathVariable long id) {
        return Result.success(orders.itemsOf(id));
    }

    @GetMapping("/{orderNo}/fulfillment")
    public Result<?> fulfillment(@PathVariable String orderNo) {
        return Result.success(afterSale.details(orderNo));
    }

    public record Decision(@NotNull Boolean approve, boolean returned, @Size(max=300) String reply) {}
    @PutMapping("/{orderNo}/refund/{requestId}")
    public Result<Void> decide(@PathVariable String orderNo,@PathVariable long requestId,@Valid @RequestBody Decision input) {
        afterSale.decide(UserContext.requireUserId(),orderNo,requestId,input.approve(),input.returned(),input.reply());
        return Result.success();
    }

    public record Shipment(@NotBlank @Size(max=50) String carrier,
                           @NotBlank @Pattern(regexp="[a-zA-Z0-9-]{4,64}",message="请输入 4-64 位运单号（字母、数字或短横线）") String tracking) {}

    @Operation(summary = "发货")
    @PutMapping("/{orderNo}/ship")
    public Result<Void> ship(@PathVariable String orderNo, @Valid @RequestBody Shipment input) {
        adminOrderService.ship(orderNo,input.carrier(),input.tracking());
        return Result.success();
    }
}
