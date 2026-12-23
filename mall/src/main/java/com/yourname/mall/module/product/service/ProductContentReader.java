package com.yourname.mall.module.product.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yourname.mall.module.product.entity.ProductSku;
import com.yourname.mall.module.product.mapper.ProductSkuMapper;
import com.yourname.mall.module.product.mapper.ProductSpuMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProductContentReader {
    private final ProductSpuMapper products;
    private final ProductSkuMapper skus;

    /** 只有冷加载时开启短事务。SPU 与全部 SKU 资料来自同一快照，不在事务里等缓存锁。 */
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public ProductContent read(long id,long version) {
        var spu=products.selectById(id);
        if (spu==null || spu.getStatus()!=1 || spu.getContentVersion()!=version) return null;
        var variants=skus.selectList(Wrappers.<ProductSku>lambdaQuery()
                .eq(ProductSku::getSpuId,id).orderByAsc(ProductSku::getId));
        return ProductContent.from(spu,variants);
    }
}
