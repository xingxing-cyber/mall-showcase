package com.yourname.mall.module.media.service.impl;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.media.mapper.MediaMapper;
import com.yourname.mall.module.media.service.MediaService;
import com.yourname.mall.module.media.vo.ImageContent;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MediaServiceImpl implements MediaService {
    private final MediaMapper mapper;
    private static final int LIMIT = 3 * 1024 * 1024;

    @Override
    public String upload(MultipartFile file) {
        long owner = UserContext.requireUserId();
        if (file.isEmpty() || file.getSize() > LIMIT) throw invalid();
        // 按实际文件内容识别，先限制像素，再解码重写，丢弃原文件名、元数据和附带内容。
        try (var in = new MemoryCacheImageInputStream(file.getInputStream()); var out = new ByteArrayOutputStream()) {
            var readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) throw invalid();
            var reader = readers.next();
            String type;
            try {
                type = reader.getFormatName().toLowerCase(java.util.Locale.ROOT);
                if (!type.equals("jpeg") && !type.equals("png")) throw invalid();
                reader.setInput(in,true,true);
                int w = reader.getWidth(0), h = reader.getHeight(0);
                if (w > 5000 || h > 5000 || (long) w*h > 10_000_000) throw invalid();
                if (!ImageIO.write(reader.read(0),type,out) || out.size() > LIMIT) throw invalid();
            } finally { reader.dispose(); }
            String id = UUID.randomUUID().toString();
            mapper.store(id, owner, "image/"+type, out.toByteArray());
            return "/api/media/" + id;
        } catch (IOException | IllegalArgumentException e) { throw invalid(); }
    }

    private BusinessException invalid() {
        return BusinessException.of(ResultCode.PARAM_ERROR,"请上传有效的 JPG 或 PNG（最多 3 MB、1000 万像素，单边不超过 5000）");
    }

    @Override
    public ImageContent image(String id) {
        return mapper.find(id);
    }
}
