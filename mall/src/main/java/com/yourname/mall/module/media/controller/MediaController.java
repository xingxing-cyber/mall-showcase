package com.yourname.mall.module.media.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.media.service.MediaService;

import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/media")
public class MediaController {
    private final MediaService service;

    @PostMapping
    public Result<String> upload(@RequestParam("file") MultipartFile file) {
        return Result.success(service.upload(file));
    }

    @GetMapping("/{id}")
    public ResponseEntity<byte[]> image(@PathVariable String id) {
        var image = service.image(id);
        if (image==null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(image.mime()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePublic())
                .body(image.content());
    }
}
