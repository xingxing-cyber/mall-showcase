package com.yourname.mall.module.product.service;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.product.entity.ProductSpu;
import com.yourname.mall.module.product.mapper.ProductSpuMapper;
import com.yourname.mall.module.product.vo.ProductDetailVO;
import com.yourname.mall.module.product.vo.ProductListVO;
import com.yourname.mall.module.product.vo.ProductPageVO;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductSpuMapper spuMapper;
    private final ProductCache cache;

    /**
     * 商品列表（分页 + 分类 + 关键词 + 排序）。
     *
     * ⚠️ 排序字段必须用白名单映射，绝不能把前端传来的字符串直接拼进 ORDER BY，
     * 那是典型的 SQL 注入点（MyBatis 的 ${} 也有同样风险）。
     */
    public ProductPageVO page(long pageNo, long pageSize,
                                    Long categoryId, String keyword, String sortBy, String kind, String feature) {
        // 限制分页参数，防止前端传 100000 把数据库拖死
        pageNo = Math.max(1, pageNo);
        pageSize = Math.min(Math.max(1, pageSize), 50);

        Page<ProductSpu> page = spuMapper.available(new Page<>(pageNo, pageSize),categoryId,keyword,sortBy,kind,feature);

        var records = page.getRecords().stream().map(this::toListVO).toList();
        return new ProductPageVO(records,page.getTotal(),page.getSize(),page.getCurrent(),page.getPages());
    }

    public ProductDetailVO detail(Long spuId) {
        if (spuId<=0) throw BusinessException.of(ResultCode.PRODUCT_NOT_FOUND,"商品不存在");
        // 首次加载恰好跨过资料版本变更时重取整组数据，绝不混合两个版本。
        for (int attempt=0;attempt<2;attempt++) {
            var live=cache.live(spuId);
            if (live.isEmpty()) throw BusinessException.of(ResultCode.PRODUCT_NOT_FOUND,"商品不存在");
            if (live.get(0).status()!=1) throw BusinessException.of(ResultCode.PRODUCT_OFF_SHELF,"商品已下架");
            var content=cache.content(spuId,live);
            if (content!=null) return content.detailView(live);
        }
        throw BusinessException.of(ResultCode.FAIL,"商品信息正在更新，请刷新重试");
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
