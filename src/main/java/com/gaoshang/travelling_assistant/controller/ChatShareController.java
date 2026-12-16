package com.gaoshang.travelling_assistant.controller;


import com.gaoshang.travelling_assistant.dto.ShareCreateDTO;
import com.gaoshang.travelling_assistant.service.ChatShareService;
import com.gaoshang.travelling_assistant.vo.ChatShareVO;
import com.gaoshang.travelling_assistant.vo.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class ChatShareController {
    private final ChatShareService chatShareService;

    /**
     * 生成分享链接（路径在 /api/chat/** 下，需登录）
     */
    @PostMapping("/api/chat/share")
    public Result<String> createShare(@Valid @RequestBody ShareCreateDTO dto) {
        return Result.ok(chatShareService.createShare(dto));
    }

    /**
     * 公开查看分享内容（免登录，任何浏览器可直接访问）
     */
    @GetMapping("/api/share/{shareKey}")
    public Result<ChatShareVO> getShareDetail(@PathVariable("shareKey") String shareKey) {
        return Result.ok(chatShareService.getShareDetail(shareKey));
    }
}
