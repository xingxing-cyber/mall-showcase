package com.yourname.mall.module.cart.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.cart.dto.CartAddDTO;
import com.yourname.mall.module.cart.entity.Cart;
import com.yourname.mall.module.cart.mapper.CartMapper;
import com.yourname.mall.module.cart.vo.CartItemVO;
import com.yourname.mall.module.product.entity.ProductSku;
import com.yourname.mall.module.product.entity.ProductSpu;
import com.yourname.mall.module.product.mapper.ProductSkuMapper;
import com.yourname.mall.module.product.mapper.ProductSpuMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CartService {

    private final CartMapper cartMapper;
    private final ProductSkuMapper skuMapper;
    private final ProductSpuMapper spuMapper;

    /**
     * 加购。
     *
     * 同一用户同一 SKU 只保留一条记录，重复加购做数量累加
     * （表上有 uk_user_sku 唯一索引兜底）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void add(Long userId, CartAddDTO dto) {
        ProductSku sku = skuMapper.selectById(dto.getSkuId());
        if (sku == null) {
            throw BusinessException.of(ResultCode.SKU_NOT_FOUND, "商品规格不存在");
        }
        ProductSpu spu = spuMapper.selectById(sku.getSpuId());
        if (spu == null || spu.getStatus() == null || spu.getStatus() != 1) {
            throw BusinessException.of(ResultCode.PRODUCT_OFF_SHELF, "商品已下架");
        }

        Cart existing = cartMapper.lockItem(userId, dto.getSkuId());
        long quantity = dto.getQuantity();
        if (existing != null && existing.getDeleted() == 0) quantity += existing.getQuantity();
        if (quantity > sku.getStock()) {
            throw BusinessException.of(ResultCode.STOCK_NOT_ENOUGH, "库存不足，当前仅剩 " + sku.getStock() + " 件");
        }
        if (existing != null) {
            cartMapper.activate(existing.getId(), (int) quantity);
            return;
        }
        Cart cart = new Cart();
        cart.setUserId(userId);
        cart.setSpuId(sku.getSpuId());
        cart.setSkuId(dto.getSkuId());
        cart.setQuantity(dto.getQuantity());
        cart.setChecked(1);
        cartMapper.insert(cart);
    }

    /**
     * 购物车列表。
     *
     * 用批量查商品避免 N+1：先取出所有 skuId/spuId，两次 IN 查询，再在内存里拼装。
     */
    public List<CartItemVO> list(Long userId) {
        List<Cart> carts = cartMapper.selectList(Wrappers.<Cart>lambdaQuery()
                .eq(Cart::getUserId, userId)
                .orderByDesc(Cart::getCreateTime));
        if (carts.isEmpty()) {
            return new ArrayList<>();
        }

        List<Long> skuIds = carts.stream().map(Cart::getSkuId).distinct().toList();
        List<Long> spuIds = carts.stream().map(Cart::getSpuId).distinct().toList();

        Map<Long, ProductSku> skuMap = skuMapper.selectBatchIds(skuIds).stream()
                .collect(Collectors.toMap(ProductSku::getId, Function.identity()));
        Map<Long, ProductSpu> spuMap = spuMapper.selectBatchIds(spuIds).stream()
                .collect(Collectors.toMap(ProductSpu::getId, Function.identity()));

        List<CartItemVO> result = new ArrayList<>(carts.size());
        for (Cart c : carts) {
            ProductSku sku = skuMap.get(c.getSkuId());
            if (sku == null) {
                // 商品被删除：跳过，不展示脏数据
                continue;
            }
            ProductSpu spu = spuMap.get(c.getSpuId());

            CartItemVO vo = new CartItemVO();
            vo.setId(c.getId());
            vo.setSpuId(c.getSpuId());
            vo.setSkuId(c.getSkuId());
            vo.setQuantity(c.getQuantity());
            vo.setChecked(c.getChecked());
            vo.setSkuName(sku.getSkuName());
            vo.setAttrs(sku.getAttrs());
            vo.setPrice(sku.getPrice());
            vo.setStock(sku.getStock());
            if (spu != null) {
                vo.setProductName(spu.getName());
                vo.setProductImage(spu.getMainImage());
            }
            vo.setSubtotal(sku.getPrice().multiply(BigDecimal.valueOf(c.getQuantity())));
            result.add(vo);
        }
        return result;
    }

    /** 修改数量（必须校验归属，防越权改别人的购物车） */
    public void updateQuantity(Long userId, Long cartId, Integer quantity) {
        if (quantity == null || quantity < 1) {
            throw BusinessException.of(ResultCode.PARAM_ERROR, "数量至少为 1");
        }
        Cart cart = requireOwn(userId, cartId);

        ProductSku sku = skuMapper.selectById(cart.getSkuId());
        if (sku == null) {
            throw BusinessException.of(ResultCode.SKU_NOT_FOUND, "商品规格不存在");
        }
        if (quantity > sku.getStock()) {
            throw BusinessException.of(ResultCode.STOCK_NOT_ENOUGH,
                    "库存不足，当前仅剩 " + sku.getStock() + " 件");
        }
        cart.setQuantity(quantity);
        cartMapper.updateById(cart);
    }

    /** 勾选/取消勾选 */
    public void updateChecked(Long userId, Long cartId, Integer checked) {
        Cart cart = requireOwn(userId, cartId);
        cart.setChecked(checked != null && checked == 1 ? 1 : 0);
        cartMapper.updateById(cart);
    }

    public void remove(Long userId, Long cartId) {
        requireOwn(userId, cartId);
        cartMapper.deleteById(cartId);
    }

    /**
     * ★ 越权防护：所有按 cartId 的操作都必须校验它属于当前用户。
     * 少了这一步，改个 id 就能操作别人的购物车。
     */
    private Cart requireOwn(Long userId, Long cartId) {
        Cart cart = cartMapper.selectById(cartId);
        if (cart == null) {
            throw BusinessException.of(ResultCode.CART_ITEM_NOT_FOUND, "购物车条目不存在");
        }
        if (!cart.getUserId().equals(userId)) {
            throw BusinessException.of(ResultCode.FORBIDDEN, "无权操作该条目");
        }
        return cart;
    }
}
