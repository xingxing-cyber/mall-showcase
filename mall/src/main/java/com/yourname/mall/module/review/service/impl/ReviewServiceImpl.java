package com.yourname.mall.module.review.service.impl;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.admin.service.OperationLog;
import com.yourname.mall.module.media.service.ImageOwnership;
import com.yourname.mall.module.order.enums.OrderStatus;
import com.yourname.mall.module.review.dto.ReviewDTO;
import com.yourname.mall.module.review.dto.ReviewReplyDTO;
import com.yourname.mall.module.review.dto.ReviewVisibilityDTO;
import com.yourname.mall.module.review.mapper.ReviewMapper;
import com.yourname.mall.module.review.service.ReviewService;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {
    private final ReviewMapper mapper;
    private final ObjectMapper json;
    private final ImageOwnership media;
    private final OperationLog logs;

    @Override
    public void create(ReviewDTO review) throws java.io.IOException {
        var images = review.images() == null ? List.<String>of() : review.images();
        images.forEach(media::requireOwned);
        // 一次写入同时核对归属和收货状态，商品标识只从订单快照取。
        try {
            int rows = mapper.create(
                review.rating(), review.content().strip(), json.writeValueAsString(images), review.orderItemId(),
                UserContext.requireUserId(), OrderStatus.COMPLETED.getCode());
            if (rows == 0) throw BusinessException.of(ResultCode.ORDER_STATUS_ILLEGAL, "仅可评价本人已收货的商品");
        } catch (DuplicateKeyException e) {
            throw BusinessException.of(ResultCode.REPEAT_SUBMIT, "该商品已经评价过了");
        }
    }

    @Override
    @Transactional(readOnly=true)
    public Map<String,Object> list(long spuId, int pageNo) {
        var summary = mapper.summary(spuId);
        var records = mapper.visible(spuId, 10L * (Math.max(1,pageNo)-1));
        readImages(records);
        return Map.of("summary", summary, "records", records);
    }

    @Override
    public PageResult<Map<String,Object>> manage(int pageNo, String keyword, String state, Integer rating) {
        String term = "%"+keyword.strip()+"%";
        if (!List.of("all","visible","hidden","pending").contains(state)) {
            throw BusinessException.of(ResultCode.PARAM_ERROR,"未知评价状态");
        }
        var page = PageResult.of(mapper.management(PageResult.request(pageNo),term,rating,state));
        readImages(page.records());
        return page;
    }

    private void requireReview(long id) {
        if (mapper.lockReview(id).isEmpty())
            throw BusinessException.of(ResultCode.PARAM_ERROR,"评价不存在");
    }

    @Override
    @Transactional
    public void reply(long id, ReviewReplyDTO body) {
        requireReview(id);
        String text = body.reply().strip();
        mapper.reply(id, text);
        logs.record("评价","商家回复","评价 #"+id);
    }

    @Override
    @Transactional
    public void visibility(long id, ReviewVisibilityDTO body) {
        requireReview(id);
        mapper.visibility(id, body.hidden());
        logs.record("评价",body.hidden()?"隐藏评价":"恢复展示","评价 #"+id);
    }

    private void readImages(List<Map<String,Object>> records) {
        for (var row : records) {
            Object images = row.get("images");
            try { row.put("images", images == null ? List.of() : json.readValue(images.toString(),String[].class)); }
            catch (java.io.IOException ignored) { row.put("images",List.of()); }
        }
    }
}
