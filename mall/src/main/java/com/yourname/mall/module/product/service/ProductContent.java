package com.yourname.mall.module.product.service;

import com.yourname.mall.module.product.entity.ProductSku;
import com.yourname.mall.module.product.entity.ProductSpu;
import com.yourname.mall.module.product.mapper.ProductSpuMapper.Live;
import com.yourname.mall.module.product.vo.ProductDetailVO;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 缓存只保存公开资料。每次返回新的 VO，绝不把实时字段写回共享对象。 */
record ProductContent(long id,long version,long categoryId,String name,String subtitle,String mainImage,
                      List<String> images,String detail,List<Variant> variants) {
    record Variant(long id,String skuName,Map<String,String> attrs,String image) {}

    static ProductContent from(ProductSpu spu,List<ProductSku> skus) {
        return new ProductContent(spu.getId(),spu.getContentVersion(),spu.getCategoryId(),spu.getName(),
                spu.getSubtitle(),spu.getMainImage(),spu.getImages(),spu.getDetail(),skus.stream()
                .map(s -> new Variant(s.getId(),s.getSkuName(),s.getAttrs(),s.getImage())).toList());
    }

    boolean matches(long expectedId,List<Live> rows) {
        if (id!=expectedId || version!=rows.get(0).version() || name==null || variants==null) return false;
        if (rows.get(0).skuId()==null) return variants.isEmpty();
        if (variants.size()!=rows.size()) return false;
        for (int i=0;i<rows.size();i++) {
            var variant=variants.get(i);
            if (variant==null || variant.skuName()==null || variant.id()!=rows.get(i).skuId()) return false;
        }
        return true;
    }

    ProductDetailVO detailView(List<Live> rows) {
        var vo=new ProductDetailVO();
        vo.setId(id);
        vo.setCategoryId(categoryId);
        vo.setName(name);
        vo.setSubtitle(subtitle);
        vo.setMainImage(mainImage);
        vo.setImages(images);
        vo.setDetail(detail);
        vo.setPrice(rows.get(0).price());
        vo.setSales(rows.get(0).sales());
        var skus=new ArrayList<ProductDetailVO.SkuVO>(variants.size());
        for (int i=0;i<variants.size();i++) {
            var variant=variants.get(i);
            var sku=new ProductDetailVO.SkuVO();
            sku.setId(variant.id());
            sku.setSkuName(variant.skuName());
            sku.setAttrs(variant.attrs());
            sku.setImage(variant.image());
            sku.setPrice(rows.get(i).skuPrice());
            sku.setStock(rows.get(i).stock());
            skus.add(sku);
        }
        vo.setSkus(skus);
        return vo;
    }
}
