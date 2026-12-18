package com.yourname.mall.module.product.service;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.product.entity.ProductSku;
import com.yourname.mall.module.product.entity.ProductSpu;
import com.yourname.mall.module.product.mapper.ProductSkuMapper;
import com.yourname.mall.module.product.mapper.ProductSpuMapper;
import com.yourname.mall.module.product.vo.ProductDetailVO;
import com.yourname.mall.module.product.vo.ProductListVO;
import com.yourname.mall.module.product.vo.ProductPageVO;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductSpuMapper spuMapper;
    private final ProductSkuMapper skuMapper;

    /**
     * 商品列表（分页 + 分类 + 关键词 + 排序）。
     *
     * ⚠️ 排序字段必须用白名单映射，绝不能把前端传来的字符串直接拼进 ORDER BY，
     * 那是典型的 SQL 注入点（MyBatis 的 ${} 也有同样风险）。
     */
    public ProductPageVO page(long pageNo, long pageSize,
                                    Long categoryId, String keyword, String sortBy) {
        // 限制分页参数，防止前端传 100000 把数据库拖死
        pageNo = Math.max(1, pageNo);
        pageSize = Math.min(Math.max(1, pageSize), 50);

        Page<ProductSpu> page = spuMapper.available(new Page<>(pageNo, pageSize),categoryId,keyword,sortBy);

        var records = page.getRecords().stream().map(this::toListVO).toList();
        return new ProductPageVO(records,page.getTotal(),page.getSize(),page.getCurrent(),page.getPages());
    }

    /** 商品详情，含全部 SKU */
    public ProductDetailVO detail(Long spuId) {
        ProductSpu spu = spuMapper.selectById(spuId);
        if (spu == null) {
            throw BusinessException.of(ResultCode.PRODUCT_NOT_FOUND, "商品不存在");
        }
        if (spu.getStatus() == null || spu.getStatus() != 1) {
            throw BusinessException.of(ResultCode.PRODUCT_OFF_SHELF, "商品已下架");
        }

        ProductDetailVO vo = new ProductDetailVO();
        vo.setId(spu.getId());
        vo.setCategoryId(spu.getCategoryId());
        vo.setName(spu.getName());
        vo.setSubtitle(spu.getSubtitle());
        vo.setMainImage(spu.getMainImage());
        vo.setImages(spu.getImages());
        vo.setDetail(spu.getDetail());
        vo.setPrice(spu.getPrice());
        vo.setSales(spu.getSales());

        List<ProductSku> skus = skuMapper.selectList(
                Wrappers.<ProductSku>lambdaQuery().eq(ProductSku::getSpuId, spuId));
        vo.setSkus(skus.stream().map(s -> {
            ProductDetailVO.SkuVO sv = new ProductDetailVO.SkuVO();
            sv.setId(s.getId());
            sv.setSkuName(s.getSkuName());
            sv.setAttrs(s.getAttrs());
            sv.setPrice(s.getPrice());
            sv.setStock(s.getStock());
            sv.setImage(s.getImage());
            return sv;
        }).collect(Collectors.toList()));

        return vo;
    }

    private ProductListVO toListVO(ProductSpu spu) {
        ProductListVO vo = new ProductListVO();
        vo.setId(spu.getId());
        vo.setCategoryId(spu.getCategoryId());
        vo.setName(spu.getName());
        vo.setSubtitle(spu.getSubtitle());
        vo.setMainImage(spu.getMainImage());
        vo.setPrice(spu.getPrice());
        vo.setSales(spu.getSales());
        return vo;
    }
}
