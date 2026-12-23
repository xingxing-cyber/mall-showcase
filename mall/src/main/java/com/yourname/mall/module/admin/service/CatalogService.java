package com.yourname.mall.module.admin.service;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.admin.mapper.CatalogMapper;
import com.yourname.mall.module.product.entity.*;
import com.yourname.mall.module.product.mapper.*;
import com.yourname.mall.module.product.service.ProductCache;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CatalogService {
    private final OperationLog logs;
    private final ProductCache cache;
    private final CategoryMapper categories;
    private final ProductSpuMapper products;
    private final ProductSkuMapper skus;
    private final CatalogMapper mapper;

    public record CategoryInput(@NotNull @PositiveOrZero Long parentId, @NotBlank @Size(max=50) String name,
                                @NotNull Integer sort) {}
    public record Variant(Long id, @NotBlank @Size(max=200) String skuName,
                          @NotNull @DecimalMin("0.01") @Digits(integer=8,fraction=2) BigDecimal price,
                          @NotNull @Min(0) @Max(100000000) Integer stock, Integer originalStock,
                          @Size(max=255) String image, @Size(max=20) Map<String,String> attrs) {}
    public record ProductInput(@NotNull @Positive Long categoryId, @NotBlank @Size(max=200) String name,
                               @Size(max=255) String subtitle, @Size(max=255) String mainImage,
                               @Size(max=20000) String detail, @NotNull @Min(0) @Max(1) Integer status,
                               @NotEmpty @Size(max=100) List<@NotNull @Valid Variant> skus) {}

    private static void check(boolean ok, String message) {
        if (!ok) throw BusinessException.of(ResultCode.PARAM_ERROR, message);
    }

    private Category category(long id) {
        var row = categories.selectOne(Wrappers.<Category>lambdaQuery().eq(Category::getId,id).last("FOR UPDATE"));
        check(row != null, "分类不存在");
        return row;
    }

    private void requireNoChildren(long id) {
        check(!categories.exists(Wrappers.<Category>lambdaQuery().eq(Category::getParentId,id)), "请先移走子分类");
    }

    @Transactional
    public Long saveCategory(Long id, CategoryInput input) {
        Category row = id == null ? new Category() : category(id);
        if (input.parentId() != 0) {
            check(!input.parentId().equals(id) && category(input.parentId()).getLevel() == 1, "仅允许选择其他一级分类");
            if (id != null) requireNoChildren(id);
        }
        row.setName(input.name().strip());
        row.setSort(input.sort());
        row.setParentId(input.parentId());
        row.setLevel(input.parentId() == 0 ? 1 : 2);
        if (id == null) categories.insert(row); else categories.updateById(row);
        logs.record("分类",id==null?"新增分类":"编辑分类","分类 #"+row.getId());
        return row.getId();
    }

    @Transactional
    public void deleteCategory(long id) {
        category(id);
        requireNoChildren(id);
        check(!products.exists(Wrappers.<ProductSpu>lambdaQuery().eq(ProductSpu::getCategoryId,id)), "分类下仍有商品");
        categories.deleteById(id);
        logs.record("分类","删除分类","分类 #"+id);
    }

    public static final int LOW_STOCK = 10;
    public record StatusBatch(@NotEmpty @Size(max=15) List<@NotNull @Positive Long> ids,
                              @NotNull @Min(0) @Max(1) Integer status) {}
    public record StockChange(@NotNull @Positive Long id, @NotNull @PositiveOrZero Integer originalStock,
                              @NotNull @Min(0) @Max(100000000) Integer stock) {}
    public record StockBatch(@NotEmpty @Size(max=15) List<@NotNull @Valid StockChange> changes) {}

    @Transactional
    public void changeStatus(StatusBatch input) {
        var ids = new TreeSet<>(input.ids());
        check(ids.size()==input.ids().size(),"请勿重复选择商品");
        for (long id : ids) {
            var row = product(id,true);
            if (row.getStatus().equals(input.status())) continue;
            mapper.setStatus(input.status(), id);
            logs.record("商品",input.status()==1?"批量上架":"批量下架","商品 #"+id);
        }
    }

    @Transactional
    public void changeStock(StockBatch input) {
        // 按固定顺序更新，任一规格在操作期间发生变化则整批回滚。
        var changes = new TreeMap<Long,StockChange>();
        for (var item : input.changes()) check(changes.put(item.id(),item)==null,"请勿重复选择规格");
        for (var item : changes.values()) {
            check(!item.stock().equals(item.originalStock()),"请只提交库存有变化的规格");
            check(mapper.changeStock(item.stock(), item.id(), item.originalStock())==1,"规格已删除或库存已变化，请刷新后重试");
            logs.record("商品","调整库存","规格 #"+item.id()+" · "+item.originalStock()+" → "+item.stock());
        }
    }

    public Map<String,Object> products(String keyword, Integer status, int pageNo) {
        return withThreshold(PageResult.of(mapper.products(PageResult.request(pageNo),"%"+keyword.strip()+"%",status)));
    }

    public List<Map<String,Object>> exportProducts(String keyword, Integer status) {
        return PageResult.export(mapper.products(PageResult.exportRequest(),"%"+keyword.strip()+"%",status));
    }

    public Map<String,Object> inventory(String keyword, String level, Long productId, Integer status, int pageNo) {
        check(Set.of("all","warning","low","empty").contains(level),"未知库存状态");
        return withThreshold(PageResult.of(mapper.inventory(PageResult.request(pageNo),
                "%"+keyword.strip()+"%",level,productId,status,LOW_STOCK)));
    }

    private Map<String,Object> withThreshold(PageResult<Map<String,Object>> page) {
        return Map.of("records",page.records(),"total",page.total(),"threshold",LOW_STOCK);
    }

    private ProductSpu product(long id, boolean lock) {
        var row = products.selectOne(Wrappers.<ProductSpu>lambdaQuery().eq(ProductSpu::getId,id).last(lock,"FOR UPDATE"));
        check(row != null, "商品不存在");
        return row;
    }

    private List<ProductSku> variants(long id, boolean lock) {
        return skus.selectList(Wrappers.<ProductSku>lambdaQuery().eq(ProductSku::getSpuId,id)
                .orderByAsc(ProductSku::getId).last(lock,"FOR UPDATE"));
    }

    public Map<String,Object> detail(long id) {
        return Map.of("product", product(id,false), "skus", variants(id,false));
    }

    @Transactional
    public Long saveProduct(Long id, ProductInput input) {
        category(input.categoryId());
        ProductSpu row = id == null ? new ProductSpu() : product(id,true);
        row.setCategoryId(input.categoryId());
        row.setName(input.name().strip());
        row.setSubtitle(Objects.toString(input.subtitle(), ""));
        row.setMainImage(Objects.toString(input.mainImage(), ""));
        row.setDetail(Objects.toString(input.detail(), ""));
        row.setStatus(input.status());
        row.setPrice(input.skus().stream().map(Variant::price).min(BigDecimal::compareTo).orElseThrow());
        if (id == null) {
            products.insert(row);
            cache.onCreated(row.getId());
        } else {
            // product(id,true) 已取得行锁。版本、资料和规格一起提交或回滚。
            row.setContentVersion(row.getContentVersion()+1);
            products.updateById(row);
        }

        // 原地更新已有规格；防止后台旧表单覆盖下单/取消后的库存。
        var remaining = variants(row.getId(),true).stream().collect(Collectors.toMap(ProductSku::getId, v -> v));
        Set<String> names = new HashSet<>();
        for (Variant inputSku : input.skus()) {
            check(names.add(inputSku.skuName().strip()), "规格名称重复");
            var sku = inputSku.id() == null ? new ProductSku() : remaining.remove(inputSku.id());
            check(sku != null, "规格不属于此商品或已被修改");
            check(sku.getId() == null || sku.getStock().equals(inputSku.originalStock()), "库存已变化，请重新打开编辑页");
            sku.setSpuId(row.getId());
            sku.setSkuName(inputSku.skuName().strip());
            sku.setAttrs(inputSku.attrs() == null ? Map.of() : inputSku.attrs());
            sku.setImage(Objects.toString(inputSku.image(), ""));
            sku.setPrice(inputSku.price());
            sku.setStock(inputSku.stock());
            if (sku.getId() == null) skus.insert(sku); else skus.updateById(sku);
        }
        remaining.values().forEach(this::removeVariant);
        logs.record("商品",id==null?"新增商品":"编辑商品","商品 #"+row.getId()+(input.status()==1?" · 在售":" · 下架"));
        return row.getId();
    }

    private void removeVariant(ProductSku sku) {
        check(mapper.reservations(sku.getId()) == 0,
                "此规格有待支付订单，暂时不能删除");
        skus.deleteById(sku.getId());
    }

    @Transactional
    public void deleteProduct(long id) {
        product(id,true);
        variants(id,true).forEach(this::removeVariant);
        products.deleteById(id);
        logs.record("商品","删除商品","商品 #"+id);
    }
}
