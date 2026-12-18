package com.yourname.mall.module.message.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.message.dto.NoticeDTO;
import com.yourname.mall.module.message.service.MessageService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MessageController {
    private final MessageService service;

    @GetMapping("/messages/unread")
    public Result<Long> unread() {
        return Result.success(service.unread());
    }

    @GetMapping("/messages")
    public Result<?> list(@RequestParam(defaultValue="false") boolean unreadOnly, @RequestParam(defaultValue="1") int pageNo) {
        return Result.success(service.list(unreadOnly,pageNo));
    }

    @PutMapping({"/messages/{id}/read","/messages/read-all"})
    public Result<Void> read(@PathVariable(required=false) Long id) {
        service.read(id);
        return Result.success();
    }

    @GetMapping("/admin/announcements")
    public Result<?> announcements(@RequestParam(defaultValue="1") int pageNo) {
        return Result.success(service.announcements(pageNo));
    }

    @PostMapping("/admin/announcements")
    public Result<Long> publish(@Valid @RequestBody NoticeDTO notice) {
        return Result.success(service.publish(notice));
    }

    @PutMapping("/admin/announcements/{id}/withdraw")
    public Result<Void> withdraw(@PathVariable long id) {
        service.withdraw(id);
        return Result.success();
    }
}
