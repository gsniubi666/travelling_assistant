package com.gaoshang.travelling_assistant.controller;

import com.gaoshang.travelling_assistant.utils.MinioUtils;
import com.gaoshang.travelling_assistant.vo.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/file")
@RequiredArgsConstructor
public class FileController {
    private final MinioUtils minioUtils;
    private static final List<String> ALLOWED_TYPES = List.of("image/jpeg", "image/png", "image/webp", "image/gif");

    @PostMapping("/upload")
    public Result<String> uploadAvatar(@RequestParam("file") MultipartFile file) {
        if (!ALLOWED_TYPES.contains(file.getContentType())) {
            return Result.fail(400, "仅支持 jpg/png/webp/gif 格式图片");
        }
        String url = minioUtils.upload(file, "avatar");
        return Result.ok(url);
    }
}
