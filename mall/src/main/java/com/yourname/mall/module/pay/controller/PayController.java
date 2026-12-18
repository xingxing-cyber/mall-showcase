package com.yourname.mall.module.pay.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.pay.dto.PayCallbackDTO;
import com.yourname.mall.module.pay.dto.PayRequestDTO;
import com.yourname.mall.module.pay.service.PayService;
import com.yourname.mall.module.pay.vo.PayVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "支付")
@RestController
@RequestMapping("/api/pay")
@RequiredArgsConstructor
public class PayController {

    private final PayService payService;

    @Operation(summary = "发起支付", description = "返回模拟支付的签名，前端拿它调回调")
    @PostMapping("/create")
    public Result<PayVO> create(@RequestBody @Valid PayRequestDTO dto) {
        return Result.success(payService.create(UserContext.requireUserId(), dto));
    }

    /**
     * 支付回调。
     *
     * 注意：这个接口在 Security 白名单里（第三方来调，不可能带我们的 JWT），
     * 安全性完全靠 sign 验签保证。
     */
    @Operation(summary = "支付回调", description = "第三方支付平台回调，靠验签鉴权")
    @PostMapping("/callback")
    public Result<Void> callback(@RequestBody @Valid PayCallbackDTO dto) {
        payService.callback(dto);
        return Result.success();
    }

    @Operation(summary = "查询支付状态")
    @GetMapping("/status/{orderNo}")
    public Result<PayVO> status(@PathVariable String orderNo) {
        return Result.success(payService.queryStatus(UserContext.requireUserId(), orderNo));
    }
}
