package com.yourname.mall.module.cart.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.cart.dto.CartAddDTO;
import com.yourname.mall.module.cart.service.CartService;
import com.yourname.mall.module.cart.vo.CartItemVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "购物车")
@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @Operation(summary = "加入购物车")
    @PostMapping
    public Result<Void> add(@RequestBody @Valid CartAddDTO dto) {
        cartService.add(UserContext.requireUserId(), dto);
        return Result.success();
    }

    @Operation(summary = "购物车列表")
    @GetMapping
    public Result<List<CartItemVO>> list() {
        return Result.success(cartService.list(UserContext.requireUserId()));
    }

    @Operation(summary = "修改数量")
    @PutMapping("/{id}")
    public Result<Void> updateQuantity(@PathVariable Long id, @RequestParam Integer quantity) {
        cartService.updateQuantity(UserContext.requireUserId(), id, quantity);
        return Result.success();
    }

    @Operation(summary = "勾选/取消勾选")
    @PutMapping("/{id}/checked")
    public Result<Void> updateChecked(@PathVariable Long id, @RequestParam Integer checked) {
        cartService.updateChecked(UserContext.requireUserId(), id, checked);
        return Result.success();
    }

    @Operation(summary = "删除")
    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable Long id) {
        cartService.remove(UserContext.requireUserId(), id);
        return Result.success();
    }
}
