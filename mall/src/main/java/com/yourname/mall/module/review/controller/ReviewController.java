package com.yourname.mall.module.review.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.review.dto.ReviewDTO;
import com.yourname.mall.module.review.dto.ReviewReplyDTO;
import com.yourname.mall.module.review.dto.ReviewVisibilityDTO;
import com.yourname.mall.module.review.service.ReviewService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class ReviewController {
    private final ReviewService service;

    @PostMapping("/reviews")
    public Result<Void> create(@Valid @RequestBody ReviewDTO review) throws java.io.IOException {
        service.create(review);
        return Result.success();
    }

    @GetMapping("/products/{spuId}/reviews")
    public Result<?> list(@PathVariable long spuId, @RequestParam(defaultValue="1") int pageNo) {
        return Result.success(service.list(spuId,pageNo));
    }

    @GetMapping("/admin/reviews")
    public Result<?> manage(@RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="") String keyword,
                            @RequestParam(defaultValue="all") String state, @RequestParam(required=false) Integer rating) {
        return Result.success(service.manage(pageNo,keyword,state,rating));
    }

    @PutMapping("/admin/reviews/{id}/reply")
    public Result<Void> reply(@PathVariable long id,@Valid @RequestBody ReviewReplyDTO body) {
        service.reply(id,body);
        return Result.success();
    }

    @PutMapping("/admin/reviews/{id}/visibility")
    public Result<Void> visibility(@PathVariable long id,@Valid @RequestBody ReviewVisibilityDTO body) {
        service.visibility(id,body);
        return Result.success();
    }
}
