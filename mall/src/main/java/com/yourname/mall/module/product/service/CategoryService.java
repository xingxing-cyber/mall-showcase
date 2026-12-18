package com.yourname.mall.module.product.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yourname.mall.module.product.entity.Category;
import com.yourname.mall.module.product.mapper.CategoryMapper;
import com.yourname.mall.module.product.vo.CategoryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryMapper categoryMapper;

    /**
     * 分类树。
     *
     * 两级分类，数据量很小（几十条），一次查全表在内存里组装，
     * 不用递归查库 —— 避免 N+1。
     */
    public List<CategoryVO> tree() {
        List<Category> all = categoryMapper.selectList(
                Wrappers.<Category>lambdaQuery()
                        .orderByAsc(Category::getSort)
                        .orderByAsc(Category::getId));

        Map<Long, List<CategoryVO>> byParent = all.stream()
                .map(this::toVO)
                .collect(Collectors.groupingBy(CategoryVO::getParentId));

        List<CategoryVO> roots = byParent.getOrDefault(0L, new ArrayList<>());
        for (CategoryVO root : roots) {
            root.setChildren(byParent.getOrDefault(root.getId(), new ArrayList<>()));
        }
        roots.sort(Comparator.comparing(CategoryVO::getSort,
                Comparator.nullsLast(Comparator.naturalOrder())));
        return roots;
    }

    private CategoryVO toVO(Category c) {
        CategoryVO vo = new CategoryVO();
        vo.setId(c.getId());
        vo.setParentId(c.getParentId());
        vo.setName(c.getName());
        vo.setLevel(c.getLevel());
        vo.setSort(c.getSort());
        vo.setIcon(c.getIcon());
        return vo;
    }
}
