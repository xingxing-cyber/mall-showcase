package com.yourname.mall.common.result;

import com.yourname.mall.common.exception.BusinessException;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.List;

/** 保持后台分页响应不变，不对外暴露 MyBatis-Plus 的内部属性。 */
public record PageResult<T>(List<T> records, long total) {
    private static final int SIZE = 15;
    private static final int EXPORT_LIMIT = 10000;

    public static <T> Page<T> request(int pageNo) {
        return request(pageNo,SIZE);
    }

    public static <T> Page<T> request(int pageNo, int size) {
        // 统计与数据查询保留完全相同的关联和筛选条件。
        return new Page<T>(Math.max(1,pageNo),size).setOptimizeCountSql(false);
    }

    public static <T> PageResult<T> of(Page<T> page) {
        return new PageResult<>(page.getRecords(),page.getTotal());
    }

    public static <T> Page<T> exportRequest() {
        return new Page<>(1,EXPORT_LIMIT+1,false);
    }

    public static <T> List<T> export(Page<T> page) {
        if (page.getRecords().size()>EXPORT_LIMIT) {
            throw BusinessException.of(ResultCode.PARAM_ERROR,"单次最多导出一万行，请缩小筛选范围");
        }
        return page.getRecords();
    }
}
