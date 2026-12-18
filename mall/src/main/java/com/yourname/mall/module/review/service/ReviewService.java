package com.yourname.mall.module.review.service;

import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.module.review.dto.ReviewDTO;
import com.yourname.mall.module.review.dto.ReviewReplyDTO;
import com.yourname.mall.module.review.dto.ReviewVisibilityDTO;

import java.util.Map;

public interface ReviewService {
    void create(ReviewDTO review) throws java.io.IOException;
    Map<String,Object> list(long spuId, int pageNo);
    PageResult<Map<String,Object>> manage(int pageNo, String keyword, String state, Integer rating);
    void reply(long id, ReviewReplyDTO body);
    void visibility(long id, ReviewVisibilityDTO body);
}
