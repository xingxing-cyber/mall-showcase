package com.yourname.mall.module.media.service;

import com.yourname.mall.module.media.vo.ImageContent;

import org.springframework.web.multipart.MultipartFile;

public interface MediaService {
    String upload(MultipartFile file);
    ImageContent image(String id);
}
